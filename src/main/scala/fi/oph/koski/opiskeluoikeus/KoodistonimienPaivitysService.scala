package fi.oph.koski.opiskeluoikeus

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.db.KoskiTables.{KoskiOpiskeluOikeudet, KoskiOpiskeluoikeusTable}
import fi.oph.koski.db.PostgresDriverWithJsonSupport.api._
import fi.oph.koski.db.{DB, KoskiOpiskeluoikeusRow, QueryMethods}
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.json.JsonDiff.jsonDiff
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log.Logging
import fi.oph.koski.schema.{Koodistokoodiviite, KoskeenTallennettavaOpiskeluoikeus, OidHenkilö, OpiskeluoikeudenTyyppi, Oppija}
import org.json4s._

import scala.util.control.NonFatal

case class KoodistonimienPäivitysPyyntö(
  koulutusmuoto: String,
  koodiviitteet: List[KoodistonimienPäivityksenKoodi],
  dryRun: Boolean,
)

case class KoodistonimienPäivityksenKoodi(koodistoUri: String, koodiarvo: String)

case class KoodistonimienPäivityksenTulos(
  dryRun: Boolean,
  koodiviitteet: List[Koodistokoodiviite],
  opiskeluoikeuksia: Int,
  päivitettävät: List[String],
  korvatut: List[KorvatutKoodiviitteet],
  muitaMuutoksia: List[KoodistonimienPäivityksenMuutMuutokset],
  virheet: List[KoodistonimienPäivityksenVirhe],
)

case class KorvatutKoodiviitteet(koodistoUri: String, koodiarvo: String, koodistoVersio: Option[Int], lukumäärä: Int)

case class KoodistonimienPäivityksenMuutMuutokset(opiskeluoikeusOid: String, muutokset: List[String])

case class KoodistonimienPäivityksenVirhe(opiskeluoikeusOid: String, virhe: String)

// Tallennus ei päivitä koodiviitteen nimeä, koska koodi haetaan tallennetulla koodistoversiolla.
// Validaatiot ohitetaan, jotta myös nykyisten sääntöjen vastaiset opiskeluoikeudet päivittyvät.
// Uudet nimet tulevat koodistovälimuistista, jonka kukin instanssi päivittää noin tunnin välein. Käynnistä kontit
// uudelleen ennen ajoa tai odota koodistomuutoksen jälkeen vähintään kaksi tuntia, jottei vanhoja nimiä vielä
// käyttävä instanssi palauta jo päivitettyjä nimiä vanhoiksi.
// Koodiviite tunnistetaan JSONista koodistoUri- ja koodiarvo-kentistä, ja ne voivat olla myös paikallisella koodilla.
// Käytä päivitystä siksi vain koodeille, jotka esiintyvät ainoastaan kansallisina koodiviitteinä, kuten opiskeluoikeuden
// ja suorituksen tyypit.
class KoodistonimienPaivitysService(application: KoskiApplication) extends QueryMethods with Logging {
  protected val db: DB = application.masterDatabase.db

  private type Koodi = (String, String)
  private val nimikentät = Set("nimi", "lyhytNimi")
  // Versio vaihdetaan nimen mukana, mutta pelkkä versioero ei aiheuta päivitystä.
  private val korvattavatKentät = nimikentät + "koodistoVersio"
  private val muuallaTallennetutKoulutusmuodot = Set(OpiskeluoikeudenTyyppi.ylioppilastutkinto, OpiskeluoikeudenTyyppi.korkeakoulutus).map(_.koodiarvo)

  private case class Käsittely(
    opiskeluoikeusOid: String,
    korvatut: List[(String, String, Option[Int])],
    muutMuutokset: List[String],
    virhe: Option[String],
  )

  def päivitä(pyyntö: KoodistonimienPäivitysPyyntö)(implicit user: KoskiSpecificSession): Either[HttpStatus, KoodistonimienPäivityksenTulos] =
    for {
      _ <- tarkistaKoulutusmuoto(pyyntö.koulutusmuoto)
      koodiviitteet <- uusimmatKoodiviitteet(pyyntö.koodiviitteet)
    } yield {
      val uudet = koodiviitteet.map(k => (k.koodistoUri, k.koodiarvo) -> JsonSerializer.serializeWithRoot(k)).toMap
      val oidit = opiskeluoikeusOidit(pyyntö.koulutusmuoto)
      logger.info(
        s"${lokiOtsikko(pyyntö.dryRun)} alkaa, koulutusmuoto ${pyyntö.koulutusmuoto}: ${oidit.size} opiskeluoikeutta, " +
          s"koodit ${koodiviitteet.map(k => s"${k.koodistoUri}/${k.koodiarvo}").mkString(", ")}"
      )
      val käsittelyt = oidit.flatMap(käsittele(_, uudet, pyyntö.dryRun))
      val onnistuneet = käsittelyt.filter(_.virhe.isEmpty)
      val tulos = KoodistonimienPäivityksenTulos(
        dryRun = pyyntö.dryRun,
        koodiviitteet = koodiviitteet,
        opiskeluoikeuksia = oidit.size,
        päivitettävät = onnistuneet.map(_.opiskeluoikeusOid).toList,
        korvatut = onnistuneet.flatMap(_.korvatut).groupBy(identity).toList.sortBy(_._1).map {
          case ((koodistoUri, koodiarvo, koodistoVersio), esiintymät) => KorvatutKoodiviitteet(koodistoUri, koodiarvo, koodistoVersio, esiintymät.size)
        },
        muitaMuutoksia = käsittelyt.collect {
          case k if k.muutMuutokset.nonEmpty => KoodistonimienPäivityksenMuutMuutokset(k.opiskeluoikeusOid, k.muutMuutokset)
        }.toList,
        virheet = käsittelyt.flatMap(k => k.virhe.map(KoodistonimienPäivityksenVirhe(k.opiskeluoikeusOid, _))).toList,
      )
      logger.info(
        s"${lokiOtsikko(pyyntö.dryRun)} valmis, koulutusmuoto ${pyyntö.koulutusmuoto}: " +
          s"${tulos.opiskeluoikeuksia} opiskeluoikeutta, ${tulos.päivitettävät.size} päivitettävää, ${tulos.virheet.size} virhettä"
      )
      tulos
    }

  private def tarkistaKoulutusmuoto(koulutusmuoto: String): Either[HttpStatus, Unit] =
    if (muuallaTallennetutKoulutusmuodot.contains(koulutusmuoto)) {
      Left(KoskiErrorCategory.badRequest(s"Koulutusmuotoa $koulutusmuoto ei tueta, koska sen opiskeluoikeuksia ei tallenneta opiskeluoikeustauluun"))
    } else {
      application.koodistoViitePalvelu.validate("opiskeluoikeudentyyppi", koulutusmuoto)
        .toRight(KoskiErrorCategory.badRequest.validation.koodisto.tuntematonKoodi(s"Tuntematon koulutusmuoto: $koulutusmuoto"))
        .map(_ => ())
    }

  private def uusimmatKoodiviitteet(koodit: List[KoodistonimienPäivityksenKoodi]): Either[HttpStatus, List[Koodistokoodiviite]] =
    if (koodit.isEmpty) {
      Left(KoskiErrorCategory.badRequest("Päivitettäviä koodeja ei annettu"))
    } else {
      HttpStatus.foldEithers(koodit.map { koodi =>
        application.koodistoViitePalvelu.validate(koodi.koodistoUri, koodi.koodiarvo)
          .toRight(KoskiErrorCategory.badRequest.validation.koodisto.tuntematonKoodi(s"Koodia ei löydy koodistosta: ${koodi.koodistoUri}/${koodi.koodiarvo}"))
          // Muuten päivitys poistaisi tallennetuista koodiviitteistä nimen.
          .filterOrElse(_.nimi.isDefined, KoskiErrorCategory.badRequest(s"Koodilla ei ole nimeä koodistossa: ${koodi.koodistoUri}/${koodi.koodiarvo}"))
      }).map(_.toList)
    }

  private def opiskeluoikeusOidit(koulutusmuoto: String): Seq[String] =
    runDbSync(
      KoskiOpiskeluOikeudet
        .filter(_.koulutusmuoto === koulutusmuoto)
        .filterNot(_.mitätöity)
        .filterNot(_.poistettu)
        .sortBy(_.id)
        .map(_.oid)
        .result
    )

  private def käsittele(oid: String, uudet: Map[Koodi, JValue], dryRun: Boolean)(implicit user: KoskiSpecificSession): Option[Käsittely] = {
    val käsittely = try {
      application.opiskeluoikeusRepository.findByOid(oid) match {
        case Left(status) => Some(Käsittely(oid, Nil, Nil, Some(status.errors.mkString(", "))))
        case Right(row) =>
          val vanhentuneet = vanhentuneetKoodiviitteet(row.data, uudet)
          Option.when(vanhentuneet.nonEmpty)(päivitäNimet(row, vanhentuneet, uudet, dryRun))
      }
    } catch {
      case NonFatal(e) =>
        logger.error(e)(s"Opiskeluoikeuden $oid koodistonimien päivitys epäonnistui")
        Some(Käsittely(oid, Nil, Nil, Some(s"Odottamaton virhe: ${e.getClass.getSimpleName}")))
    }
    käsittely.foreach(lokita(_, dryRun))
    käsittely
  }

  // Käsittelyt lokitetaan yksitellen, jotta tehdystä jää jälki, vaikka pitkän ajon vastaus jäisi saamatta.
  private def lokita(käsittely: Käsittely, dryRun: Boolean): Unit = {
    val tulos = käsittely.virhe.map(virhe => s"epäonnistui: $virhe").getOrElse(if (dryRun) "päivitettävä" else "päivitetty")
    val koodit = käsittely.korvatut.map { case (koodistoUri, koodiarvo, _) => s"$koodistoUri/$koodiarvo" }.distinct
    val osat = List(
      Some(s"opiskeluoikeus ${käsittely.opiskeluoikeusOid} $tulos"),
      Option.when(koodit.nonEmpty)(s"koodit: ${koodit.mkString(", ")}"),
      Option.when(käsittely.muutMuutokset.nonEmpty)(s"muut muutokset: ${käsittely.muutMuutokset.mkString(", ")}"),
    ).flatten
    logger.info(s"${lokiOtsikko(dryRun)}: ${osat.mkString("; ")}")
  }

  private def lokiOtsikko(dryRun: Boolean): String = s"Koodistonimien päivitys${if (dryRun) " (dry run)" else ""}"

  private def päivitäNimet(
    row: KoskiOpiskeluoikeusRow,
    vanhentuneet: List[JObject],
    uudet: Map[Koodi, JValue],
    dryRun: Boolean,
  )(implicit user: KoskiSpecificSession): Käsittely = {
    val korvatut = vanhentuneet.flatMap(obj => koodi(obj).map { case (koodistoUri, koodiarvo) => (koodistoUri, koodiarvo, koodistoVersio(obj)) })
    val päivitettyData = korvaaKoodiviitteet(row.data, uudet)
    // Ei row.toOpiskeluoikeus, koska sen FilterNonAnnotationableSensitiveData-suodatus hävittäisi tietoja tallennuksessa.
    KoskiOpiskeluoikeusTable.readAsOpiskeluoikeus(päivitettyData, row.oid, row.versionumero, row.aikaleima) match {
      case Left(errors) =>
        Käsittely(row.oid, korvatut, Nil, Some(s"Deserialisointi epäonnistui: ${errors.map(_.path).distinct.mkString(", ")}"))
      case Right(opiskeluoikeus) =>
        // Tyhjä, jos tallennus muuttaa vain koodiviitteitä.
        val tallennettavaData = KoskiOpiskeluoikeusTable.updatedFieldValues(opiskeluoikeus, row.versionumero + 1)._1
        val muutMuutokset = jsonDiff(päivitettyData, tallennettavaData).arr.map(op => s"${(op \ "op").values} ${(op \ "path").values}")
        val virhe =
          if (muutMuutokset.nonEmpty) Some("Tallennus muuttaisi myös muita tietoja kuin koodiviitteitä")
          else if (dryRun) None
          else tallenna(row, opiskeluoikeus).left.toOption
        Käsittely(row.oid, korvatut, muutMuutokset, virhe)
    }
  }

  // Kirjoitus kulkee tavallisen tallennuksen kautta, joten versiohistoria, audit-loki ja perustiedot päivittyvät.
  private def tallenna(row: KoskiOpiskeluoikeusRow, opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus)(implicit user: KoskiSpecificSession): Either[String, Unit] =
    application.oppijaFacade.createOrUpdate(
      Oppija(OidHenkilö(row.oppijaOid), List(opiskeluoikeus)),
      allowUpdate = true,
      skipGlobaaliValidation = true,
      skipValidations = true,
    ) match {
      case Right(versiot) if versiot.opiskeluoikeudet.exists(_.versionumero > row.versionumero) => Right(())
      case Right(_) => Left("Tallennus ei muuttanut opiskeluoikeutta")
      case Left(status) => Left(status.errors.mkString(", "))
    }

  private def vanhentuneetKoodiviitteet(data: JValue, uudet: Map[Koodi, JValue]): List[JObject] =
    data.filter {
      case obj: JObject => korvaavaKoodiviite(obj, uudet).isDefined
      case _ => false
    }.collect { case obj: JObject => obj }

  private def korvaaKoodiviitteet(json: JValue, uudet: Map[Koodi, JValue]): JValue = json match {
    case obj: JObject =>
      korvaavaKoodiviite(obj, uudet) match {
        case Some(uusi) => JObject(obj.obj.filterNot { case (kenttä, _) => korvattavatKentät.contains(kenttä) } ++ kentät(uusi, korvattavatKentät))
        case None => JObject(obj.obj.map { case (kenttä, arvo) => (kenttä, korvaaKoodiviitteet(arvo, uudet)) })
      }
    case JArray(arvot) => JArray(arvot.map(korvaaKoodiviitteet(_, uudet)))
    case muu => muu
  }

  private def korvaavaKoodiviite(obj: JObject, uudet: Map[Koodi, JValue]): Option[JValue] =
    koodi(obj).flatMap(uudet.get).filter(uusi => kentät(uusi, nimikentät).toSet != kentät(obj, nimikentät).toSet)

  private def koodi(obj: JObject): Option[Koodi] =
    (obj \ "koodistoUri", obj \ "koodiarvo") match {
      case (JString(koodistoUri), JString(koodiarvo)) => Some((koodistoUri, koodiarvo))
      case _ => None
    }

  private def koodistoVersio(obj: JObject): Option[Int] =
    obj \ "koodistoVersio" match {
      case JInt(versio) => Some(versio.toInt)
      case JLong(versio) => Some(versio.toInt)
      case _ => None
    }

  private def kentät(json: JValue, nimet: Set[String]): List[JField] = json match {
    case JObject(kaikki) => kaikki.filter { case (kenttä, _) => nimet.contains(kenttä) }
    case _ => Nil
  }
}
