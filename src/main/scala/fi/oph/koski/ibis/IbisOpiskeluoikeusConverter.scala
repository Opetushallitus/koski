package fi.oph.koski.ibis

import fi.oph.koski.http.HttpStatus
import fi.oph.koski.koodisto.KoodistoViitePalvelu
import fi.oph.koski.schema._
import fi.oph.koski.validation.ValidatingAndResolvingExtractor
import fi.oph.scalaschema.{SerializationContext, Serializer}
import org.json4s.JsonAST.JString
import org.json4s.jackson.JsonMethods

import java.time.{LocalDate, Month}

case class IbisKonversiovirhe(iboTunniste: String, syyt: List[String])

object IbisKonversiovirhe {
  def syyt(status: HttpStatus): List[String] = status.errors.map(_.message match {
    case JString(syy) => syy
    case syy => JsonMethods.compact(syy)
  })
}

// IB Diploman (IBO) oppilaitos ja koulutustoimija on sen myöntävä IBO.
object IBO {
  val oid = "1.2.246.562.10.58749965420"
  val oppilaitos: Oppilaitos = Oppilaitos(oid)
  // Toimipisteelle ja myöntäjälle, koska pelkän oidin sisältävä Oppilaitos deserialisoituu OidOrganisaatioksi.
  val organisaatio: OidOrganisaatio = OidOrganisaatio(oid)
}

class IbisOpiskeluoikeusConverter(
  koodistoViitePalvelu: KoodistoViitePalvelu,
  validatingAndResolvingExtractor: ValidatingAndResolvingExtractor,
) {
  // Virheet kerätään listaan, jotta rivin kaikki virheet saadaan tuonnin tulokseen kerralla.
  private type Muunnos[A] = Either[List[String], A]

  private val serializationContext = SerializationContext(KoskiSchema.schemaFactory)
  private val deserializationContext = KoskiSchema.strictDeserialization

  private val tuotavatCategoryArvot = Set(IbisCategory.Diploma, IbisCategory.Retake)
  private val tuotavatTulokset = Set(IbisResultCode.DiplomaAwarded, IbisResultCode.BilingualDiplomaAwarded)

  private val tutkintokertojenKuukaudet = Set(Month.MAY, Month.NOVEMBER)

  def convert(record: IbisRecord, olemassaOlevaDiploma: Option[IBDiplomaOpiskeluoikeus]): Either[IbisKonversiovirhe, IBDiplomaOpiskeluoikeus] = {
    val opiskeluoikeus = for {
      // Riviltä, jota ei tuoda, ei kerätä muita virheitä.
      _ <- tarkistaTuotava(record)
      diploma <- yhdessä(
        vahvistuspäivä(record, olemassaOlevaDiploma),
        koodi("ibdiplomaresult", record.resultCode),
        examinationSession(record.session),
        kaikki(arvioidutOppiaineet(record).map(convertSubject)),
      ) { (vahvistuspäivä, result, session, osasuoritukset) =>
        IBDiplomaOpiskeluoikeus(
          oid = olemassaOlevaDiploma.flatMap(_.oid),
          oppilaitos = Some(IBO.oppilaitos),
          tila = IBDiplomaOpiskeluoikeudenTila(List(
            IBDiplomaOpiskeluoikeusjakso(vahvistuspäivä, Koodistokoodiviite("valmistunut", "koskiopiskeluoikeudentila"))
          )),
          suoritukset = List(IBDiplomanSuoritus(
            toimipiste = IBO.organisaatio,
            vahvistus = Some(Päivämäärävahvistus(vahvistuspäivä, IBO.organisaatio)),
            examinationSession = session,
            totalPoints = record.totalPoints,
            corePoints = record.corePoints,
            result = result,
            retake = record.category == IbisCategory.Retake,
            osasuoritukset = Some(osasuoritukset),
          )),
          iboTunniste = record.iboTunniste,
        )
      }
      täydennetty <- täydennäKoodistoYmsMerkkijonot(diploma)
    } yield täydennetty
    // Sama virhe, kuten tuntematon kuukausi, voi toistua usean oppiaineen kohdalla.
    opiskeluoikeus.left.map(syyt => IbisKonversiovirhe(record.iboTunniste, syyt.distinct))
  }

  // Tuonnin tulokseen: tiedot, jotka jätetään pois hylkäämättä riviä.
  def varoitukset(record: IbisRecord): List[String] = record.subjects.flatMap { subject =>
    if (IbisSubject.noGradeCodes.contains(subject.grade)) {
      List(s"Oppiaine ${oppiaineenKuvaus(subject)} (${subject.level}) jätetään pois, koska arvosanan tilalla on ${subject.grade} (${IbisSubject.noGradeCodes(subject.grade)})")
    } else {
      Option.when(subject.level == "EE" && IbisOppiainekartta.get(subject.code).isEmpty)(
        s"Extended essayn aineelle ${subject.code} ei ole vastinetta Koskessa, joten aine jätetään pois"
      ).toList
    }
  }

  // IBO:n oppiainekoodi ja, jos koodille on vastine, Kosken oppiaineen nimi.
  private def oppiaineenKuvaus(subject: IbisSubject): String =
    IbisOppiainekartta.get(subject.code)
      .map {
        case IbisKieliOppiaine(tunniste, kieli) => s"${koodinNimi("oppiaineetib", tunniste)}, ${koodinNimi("kielivalikoima", kieli)}"
        case IbisMuuOppiaine(tunniste) => koodinNimi("oppiaineetib", tunniste)
      }
      .map(nimi => s"${subject.code} $nimi")
      .getOrElse(subject.code)

  private def koodinNimi(koodistoUri: String, koodiarvo: String): String =
    koodistoViitePalvelu.validate(koodistoUri, koodiarvo).flatMap(_.nimi).map(_.get("fi")).getOrElse(koodiarvo)

  def tarkistaTuotava(record: IbisRecord): Either[List[String], Unit] = {
    if (!tuotavatCategoryArvot.contains(record.category)) {
      Left(List(s"CATEGORY-arvoa ${record.category} ei tuoda Koskeen"))
    } else if (!tuotavatTulokset.contains(record.resultCode)) {
      Left(List(s"Tuloskoodia '${record.resultCode}' ei tuoda Koskeen"))
    } else {
      Right(())
    }
  }

  private def vahvistuspäivä(record: IbisRecord, olemassaOlevaDiploma: Option[IBDiplomaOpiskeluoikeus]): Muunnos[LocalDate] = {
    val alkuperäinen = olemassaOlevaDiploma
      .filter(_ => record.category == IbisCategory.Retake)
      .flatMap(_.suoritukset.headOption)
      .flatMap(_.vahvistus)
      .map(_.päivä)
    record.lastChangeDate
      .toRight(List("LAST CHANGE DATE puuttuu"))
      .map(päivä => alkuperäinen.getOrElse(päivä))
  }

  private def arvioidutOppiaineet(record: IbisRecord): List[IbisSubject] =
    record.subjects.filterNot(s => IbisSubject.noGradeCodes.contains(s.grade))

  private def convertSubject(subject: IbisSubject): Muunnos[IBDiplomanOsasuoritus] = {
    subject.level match {
      // Extended essayn aine on vapaaehtoinen tieto, joten vastineeton aine ei hylkää riviä kuten HL/SL-oppiaine.
      case "EE" =>
        val essay = sequenceOption(IbisOppiainekartta.get(subject.code).map(diplomanOppiaine(_, taso = None)))
          .map(aine => IBDiplomanExtendedEssay(aine = aine))
        coreSuoritus(subject, essay)
      case "TK" =>
        coreSuoritus(subject, Right(IBDiplomanTheoryOfKnowledge()))
      case "HL" | "SL" =>
        val koulutusmoduuli = for {
          oppiaine <- IbisOppiainekartta.get(subject.code).toRight(List(s"IBO:n oppiaineelle ${subject.code} ei ole vastinetta Koskessa"))
          taso <- koodi("oppiaineentasoib", subject.level)
          moduuli <- diplomanOppiaine(oppiaine, Some(taso))
        } yield moduuli
        yhdessä(koulutusmoduuli, examinationSession(subject.session), koodi("arviointiasteikkoib", subject.grade)) { (moduuli, session, arvosana) =>
          val arviointi = Some(List(IBDiplomanOppiaineenArviointi(arvosana)))
          if (subject.additional) {
            IBDiplomanAdditionalSubjectSuoritus(koulutusmoduuli = moduuli, examinationSession = session, arviointi = arviointi)
          } else {
            IBDiplomanOppiaineenSuoritus(koulutusmoduuli = moduuli, examinationSession = session, arviointi = arviointi)
          }
        }
      case muu =>
        Left(List(s"Tuntematon oppiaineen taso $muu"))
    }
  }

  private def coreSuoritus(subject: IbisSubject, koulutusmoduuli: Muunnos[IBDiplomanCoreOppiaine]): Muunnos[IBDiplomanCoreSuoritus] =
    yhdessä(koulutusmoduuli, examinationSession(subject.session), koodi("arviointiasteikkocorerequirementsib", subject.grade)) { (moduuli, session, arvosana) =>
      IBDiplomanCoreSuoritus(
        koulutusmoduuli = moduuli,
        examinationSession = session,
        arviointi = Some(List(IBDiplomanCoreArviointi(arvosana))),
      )
    }

  private def diplomanOppiaine(oppiaine: IbisOppiaine, taso: Option[Koodistokoodiviite]): Muunnos[IBDiplomanOppiaine] =
    koodi("oppiaineetib", oppiaine.tunniste).flatMap { tunniste =>
      oppiaine match {
        case IbisKieliOppiaine(_, kieli) => koodi("kielivalikoima", kieli).map(IBDiplomanKieliOppiaine(tunniste, taso, _))
        case IbisMuuOppiaine(_) => Right(IBDiplomanMuuOppiaine(tunniste, taso))
      }
    }

  private def examinationSession(session: IbisSession): Muunnos[IBExaminationSession] =
    tutkintokertojenKuukaudet.find(_.name == session.month)
      .map(kuukausi => IBExaminationSession(session.year, kuukausi.getValue))
      .toRight(List(s"Tuntematon tutkintokerran kuukausi ${session.month}"))

  private def koodi(koodistoUri: String, koodiarvo: String): Muunnos[Koodistokoodiviite] =
    koodistoViitePalvelu.validate(koodistoUri, koodiarvo)
      .toRight(List(s"Koodiarvoa '$koodiarvo' ei löydy koodistosta $koodistoUri"))

  // Serialisoi ja deserialisoi opiskeluoikeus, jotta koodistoarvoille ja organisaatioille haetaan nimet samoin kuin
  // muille Koskeen tallennettaville opiskeluoikeuksille (vrt. YtrDownloadOppijaConverter).
  private def täydennäKoodistoYmsMerkkijonot(opiskeluoikeus: IBDiplomaOpiskeluoikeus): Muunnos[IBDiplomaOpiskeluoikeus] = {
    val json = Serializer.serialize(opiskeluoikeus, serializationContext)
    validatingAndResolvingExtractor.extract[IBDiplomaOpiskeluoikeus](deserializationContext)(json)
      .left.map(status => IbisKonversiovirhe.syyt(status).map(syy => s"Opiskeluoikeuden täydentäminen epäonnistui: $syy"))
  }

  private def yhdessä[A, B, C, D](a: Muunnos[A], b: Muunnos[B], c: Muunnos[C])(f: (A, B, C) => D): Muunnos[D] =
    (a, b, c) match {
      case (Right(x), Right(y), Right(z)) => Right(f(x, y, z))
      case _ => Left(List(a, b, c).flatMap(_.left.getOrElse(Nil)))
    }

  private def yhdessä[A, B, C, D, E](a: Muunnos[A], b: Muunnos[B], c: Muunnos[C], d: Muunnos[D])(f: (A, B, C, D) => E): Muunnos[E] =
    (a, b, c, d) match {
      case (Right(w), Right(x), Right(y), Right(z)) => Right(f(w, x, y, z))
      case _ => Left(List(a, b, c, d).flatMap(_.left.getOrElse(Nil)))
    }

  private def kaikki[A](muunnokset: List[Muunnos[A]]): Muunnos[List[A]] =
    muunnokset.partitionMap(identity) match {
      case (Nil, arvot) => Right(arvot)
      case (virheet, _) => Left(virheet.flatten)
    }

  private def sequenceOption[A](x: Option[Muunnos[A]]): Muunnos[Option[A]] =
    x.map(_.map(Some(_))).getOrElse(Right(None))
}
