package fi.oph.koski.ibis

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.{AccessType, KoskiSpecificSession}
import fi.oph.koski.log.KoskiOperation.{IBIS_ESIKATSELU, IBIS_TALLENNUS, KoskiOperation}
import fi.oph.koski.log.{AuditLog, KoskiAuditLogMessage, KoskiAuditLogMessageField}
import fi.oph.koski.oppija.OppijaServletOppijaAdder
import fi.oph.koski.schema.{IBDiplomaOpiskeluoikeus, OidHenkilö, Oppija}
import fi.oph.koski.tiedonsiirto.TiedonsiirtoError
import org.json4s.JsonAST.{JObject, JString}

import java.time.LocalDate

case class IbisYhdistettyOppija(
  oppijaOid: String,
  diplomanOid: Option[String],
)

case class IbisTuonninTulos(
  tallennettu: Boolean,
  jäsennysvirheet: List[IbisParseError],
  rivit: List[IbisTuonninRivi],
)

case class IbisTuonninRivi(
  iboTunniste: String,
  tila: String,
  oppijaOid: Option[String] = None,
  diplomanOid: Option[String] = None,
  virheet: List[String] = Nil,
  varoitukset: List[String] = Nil,
)

object IbisTuonninRivinTila {
  val Uusi = "uusi"
  val Päivitys = "päivitys"
  val Hylätty = "hylätty"
}

class IbisService(application: KoskiApplication) {
  // TODO TOR-747: Vahvistuspäivä on kiinteä, kunnes PO päättää, mistä se saadaan.
  private val vahvistuspäivä = LocalDate.of(2026, 7, 6)

  // Audit-lokiviestin pituus on rajattu (ks. OpiskeluoikeusOiditAuditLog).
  private val tunnisteitaAuditLokiviestissä = 100

  private lazy val repository = new IbisOpiskeluoikeusRepository(application.masterDatabase.db)
  private lazy val converter = new IbisOpiskeluoikeusConverter(
    application.koodistoViitePalvelu,
    application.validatingAndResolvingExtractor,
  )
  // Tuonti tallentaa oppija-rajapinnan tavoin, jotta tallennukset näkyvät tiedonsiirtolokissa.
  private lazy val oppijaAdder = new OppijaServletOppijaAdder(application)
  private def iboOppilaitos = application.organisaatioRepository.getOrganisaatio(IBO.oid).map(_.toOidOrganisaatio)

  // Validoi diplomat kuten tallennus, mutta ei tallenna niitä eikä kirjaa tiedonsiirtolokiin.
  def esikatsele(tiedosto: Array[Byte])(implicit user: KoskiSpecificSession): IbisTuonninTulos =
    käsitteleCsv(tiedosto, IBIS_ESIKATSELU, tallennettu = false)(
      käsitteleDiploma = (oppija, diploma) => validoi(oppija, diploma).map(_ => oppija.diplomanOid),
      kirjaaHylätty = (_, _, _) => (),
    )

  def tuo(tiedosto: Array[Byte])(implicit user: KoskiSpecificSession): IbisTuonninTulos =
    käsitteleCsv(tiedosto, IBIS_TALLENNUS, tallennettu = true)(
      käsitteleDiploma = (oppija, diploma) =>
        oppijaAdder.add(user, JsonSerializer.serialize(Oppija(OidHenkilö(oppija.oppijaOid), List(diploma))), allowUpdate = true, requestDescription = "IBIS-tuonti")
          .map(_.opiskeluoikeudet.headOption.map(_.oid)),
      kirjaaHylätty = (rivi, oppijaOid, virhe) => kirjaaTiedonsiirtovirhe(rivi, oppijaOid, virhe),
    )

  private def validoi(oppija: IbisYhdistettyOppija, diploma: IBDiplomaOpiskeluoikeus)(implicit user: KoskiSpecificSession): Either[HttpStatus, Oppija] =
    application.validator.updateFieldsAndValidateAsJson(Oppija(OidHenkilö(oppija.oppijaOid), List(diploma)))(user, AccessType.write)

  // Ennen tallennusta hylätyistä riveistä kirjataan vain henkilö ja IBO-tunniste, ei tiedoston sisältöä.
  private def kirjaaTiedonsiirtovirhe(rivi: IbisRecord, oppijaOid: Option[String], virhe: HttpStatus)(implicit user: KoskiSpecificSession): Unit = {
    val henkilö = oppijaOid
      .map(oid => JObject("oid" -> JString(oid)))
      .getOrElse(JObject("etunimet" -> JString(rivi.firstName), "kutsumanimi" -> JString(rivi.firstName), "sukunimi" -> JString(rivi.lastName)))
    val tiedot = JObject("henkilö" -> henkilö, "iboTunniste" -> JString(rivi.iboTunniste))
    application.tiedonsiirtoService.storeTiedonsiirtoResult(
      user,
      oppijaOid.map(OidHenkilö(_)),
      None,
      Some(tiedot),
      Some(TiedonsiirtoError(tiedot, virhe.errors)),
      oletusOppilaitos = iboOppilaitos,
    )
  }

  // käsitteleDiploma palauttaa diploman oidin, jos se on tiedossa. kirjaaHylätty saa rivit, jotka hylätään ennen tallennusta.
  private def käsitteleCsv(tiedosto: Array[Byte], operaatio: KoskiOperation, tallennettu: Boolean)(
    käsitteleDiploma: (IbisYhdistettyOppija, IBDiplomaOpiskeluoikeus) => Either[HttpStatus, Option[String]],
    kirjaaHylätty: (IbisRecord, Option[String], HttpStatus) => Unit,
  )(implicit user: KoskiSpecificSession): IbisTuonninTulos = {
    val (jäsennysvirheet, rivit) = IbisCsvParser.parse(tiedosto)
    rivit.map(_.iboTunniste).grouped(tunnisteitaAuditLokiviestissä).foreach { tunnisteet =>
      AuditLog.log(KoskiAuditLogMessage(operaatio, user, Map(KoskiAuditLogMessageField.iboTunniste -> tunnisteet.mkString(","))))
    }
    IbisTuonninTulos(
      tallennettu = tallennettu,
      jäsennysvirheet = jäsennysvirheet,
      rivit = yhdistäOppijoihin(rivit).map { case (rivi, yhdistetty) =>
        (converter.tarkistaTuotava(rivi), yhdistetty) match {
          // Rivejä, joita ei tuoda (esim. CATEGORY COURSE tai tulos F), ei kirjata tiedonsiirtovirheiksi.
          case (Left(syyt), _) =>
            IbisTuonninRivi(rivi.iboTunniste, IbisTuonninRivinTila.Hylätty, oppijaOid = yhdistetty.toOption.map(_.oppijaOid), virheet = syyt)
          case (Right(_), Left(virhe)) =>
            kirjaaHylätty(rivi, None, virhe)
            IbisTuonninRivi(rivi.iboTunniste, IbisTuonninRivinTila.Hylätty, virheet = IbisKonversiovirhe.syyt(virhe))
          case (Right(_), Right(oppija)) =>
            val tulos = converter.convert(rivi, oppija.diplomanOid, vahvistuspäivä) match {
              case Left(konversiovirhe) =>
                val virhe = HttpStatus.fold(konversiovirhe.syyt.map(KoskiErrorCategory.badRequest(_)))
                kirjaaHylätty(rivi, Some(oppija.oppijaOid), virhe)
                Left(virhe)
              case Right(diploma) =>
                käsitteleDiploma(oppija, diploma)
            }
            IbisTuonninRivi(
              iboTunniste = rivi.iboTunniste,
              tila = tulos.fold(
                _ => IbisTuonninRivinTila.Hylätty,
                _ => if (oppija.diplomanOid.isDefined) IbisTuonninRivinTila.Päivitys else IbisTuonninRivinTila.Uusi,
              ),
              oppijaOid = Some(oppija.oppijaOid),
              diplomanOid = tulos.toOption.flatten.orElse(oppija.diplomanOid),
              virheet = tulos.fold(IbisKonversiovirhe.syyt, _ => Nil),
              varoitukset = converter.varoitukset(rivi),
            )
        }
      },
    )
  }

  def yhdistäOppijoihin(rivit: List[IbisRecord]): List[(IbisRecord, Either[HttpStatus, IbisYhdistettyOppija])] = {
    val tunnisteet = rivit.map(_.iboTunniste.toLowerCase)
    val löydetyt = masterOideilla(repository.findByIboTunnisteet(tunnisteet.toSet))
    rivit.zip(tunnisteet).map { case (rivi, tunniste) =>
      if (tunnisteet.count(_ == tunniste) > 1) {
        rivi -> Left(KoskiErrorCategory.badRequest("Sama IBO-tunniste on tiedostossa usealla rivillä"))
      } else {
        rivi -> IbisService.yhdistäOppijaan(löydetyt.filter(_.iboTunniste == tunniste))
      }
    }
  }

  // Saman henkilön opiskeluoikeudet voivat olla linkitetyillä oideilla, joten ne yhdistetään master-oidiin.
  private def masterOideilla(löydetyt: Seq[IbisTunnisteenOpiskeluoikeus]): Seq[IbisTunnisteenOpiskeluoikeus] =
    if (löydetyt.isEmpty) {
      löydetyt
    } else {
      val masterit = application.opintopolkuHenkilöFacade.findMasterOppijat(löydetyt.map(_.oppijaOid).distinct.toList)
      löydetyt.map(löydetty => löydetty.copy(oppijaOid = masterit.get(löydetty.oppijaOid).map(_.oid).getOrElse(löydetty.oppijaOid)))
    }
}

object IbisService {
  def yhdistäOppijaan(löydetyt: Seq[IbisTunnisteenOpiskeluoikeus]): Either[HttpStatus, IbisYhdistettyOppija] = {
    val oppijat = löydetyt.map(_.oppijaOid).distinct
    val diplomat = löydetyt.filter(_.opiskeluoikeus.isInstanceOf[IBDiplomaOpiskeluoikeus])

    if (oppijat.size > 1) {
      Left(KoskiErrorCategory.conflict.löytyiEnemmänKuinYksiRivi(s"IBO-tunnisteella löytyy usean oppijan opiskeluoikeuksia (${oppijat.sorted.mkString(", ")})"))
    } else if (diplomat.size > 1) {
      Left(KoskiErrorCategory.conflict.löytyiEnemmänKuinYksiRivi(s"IBO-tunnisteella löytyy oppijalta ${oppijat.mkString(", ")} useampi IB Diploman (IBO) opiskeluoikeus"))
    } else {
      oppijat.headOption
        .map(oppijaOid => IbisYhdistettyOppija(oppijaOid, diplomat.headOption.flatMap(_.opiskeluoikeus.oid)))
        .toRight(KoskiErrorCategory.notFound.oppijaaEiLöydy("Oppijaa ei voitu tunnistaa, koska IBO-tunnisteella ei löytynyt olemassa olevaa opiskeluoikeutta"))
    }
  }
}
