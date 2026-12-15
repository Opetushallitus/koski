package fi.oph.koski.ibis

import fi.oph.koski.documentation.ExamplesIBDiploma
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.schema._
import fi.oph.koski.{KoskiApplicationForTests, TestEnvironment}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate
import scala.io.Source

class IbisOpiskeluoikeusConverterSpec extends AnyFreeSpec with TestEnvironment with Matchers {
  private def rivitTiedostosta(nimi: String): List[IbisRecord] =
    IbisCsvParser.parse(Source.fromInputStream(getClass.getResourceAsStream(s"/ibis/$nimi"), "UTF-8").mkString)._2

  private lazy val rivit = rivitTiedostosta("esimerkki.csv")

  private val converter = new IbisOpiskeluoikeusConverter(
    KoskiApplicationForTests.koodistoViitePalvelu,
    KoskiApplicationForTests.validatingAndResolvingExtractor,
  )

  private val vahvistuspäivä = LocalDate.of(2016, 7, 6)

  private def rivi(iboTunniste: String): IbisRecord = rivit.find(_.iboTunniste == iboTunniste).get

  private def coreOppiaineet(oo: IBDiplomaOpiskeluoikeus): List[IBDiplomanCoreOppiaine] =
    oo.suoritukset.head.osasuoritukset.toList.flatten.collect { case s: IBDiplomanCoreSuoritus => s.koulutusmoduuli }

  "Diploma awarded" - {
    val oo = converter.convert(rivi("abc123"), None).toOption.get
    val suoritus = oo.suoritukset.head

    "saa tunnisteen, IBO:n oppilaitokseksi ja valmistunut-tilan vahvistuspäivälle" in {
      oo.oid should be(None)
      oo.iboTunniste should be("abc123")
      oo.oppilaitos.map(_.oid) should be(Some(IBO.oid))
      oo.koulutustoimija should be(None)
      oo.tila.opiskeluoikeusjaksot.map(j => (j.alku, j.tila.koodiarvo)) should be(List((vahvistuspäivä, "valmistunut")))
      oo.alkamispäivä should be(Some(vahvistuspäivä))
      oo.päättymispäivä should be(Some(vahvistuspäivä))
    }

    "saa olemassa olevan diploman oidin, jotta tuonti päivittää sen" in {
      val diploma = ExamplesIBDiploma.opiskeluoikeus.copy(oid = Some("1.2.246.562.15.12345678901"))
      converter.convert(rivi("abc123"), Some(diploma)).toOption.flatMap(_.oid) should be(diploma.oid)
    }

    "saa pisteet, tuloksen, tutkintokerran, IBO:n toimipisteeksi ja vahvistuksen" in {
      suoritus.totalPoints should be(Some(37))
      suoritus.corePoints should be(Some(2))
      suoritus.result.koodiarvo should be("D")
      suoritus.examinationSession should be(IBExaminationSession(year = 2016, month = 5))
      suoritus.vahvistus.map(_.päivä) should be(Some(vahvistuspäivä))
      suoritus.toimipiste.oid should be(IBO.oid)
      suoritus.vahvistus.map(_.myöntäjäOrganisaatio).collect { case o: OrganisaatioWithOid => o.oid } should be(Some(IBO.oid))
    }

    "merkitsee osasuorituksille tutkintokerran" in {
      val kerrat = suoritus.osasuoritukset.toList.flatten.map(_.examinationSession).distinct
      kerrat should be(List(IBExaminationSession(year = 2016, month = 5)))
    }

    "muuntaa oppiaineet tasoineen, kielineen ja arvosanoineen" in {
      val oppiaineet = suoritus.osasuoritukset.toList.flatten.collect { case s: IBDiplomanOppiaineenSuoritus => s }
      oppiaineet should have length 6
      val kieli = oppiaineet.head.koulutusmoduuli.asInstanceOf[IBDiplomanKieliOppiaine]
      kieli.tunniste.koodiarvo should be("A")
      kieli.kieli.koodiarvo should be("FI")
      kieli.taso.map(_.koodiarvo) should be(Some("HL"))
      oppiaineet.head.viimeisinArvosana should be(Some("7"))
      oppiaineet.map(_.koulutusmoduuli.tunniste.koodiarvo) should be(List("A", "B", "HIS", "BIO", "MATAA", "PHY"))
    }

    "muuntaa extended essayn aineineen ja theory of knowledgen" in {
      val core = coreOppiaineet(oo)
      core.map(_.tunniste.koodiarvo) should be(List("EE", "TOK"))
      val aine = core.head.asInstanceOf[IBDiplomanExtendedEssay].aine.get
      aine.tunniste.koodiarvo should be("HIS")
      aine.taso should be(None)
      core(1) shouldBe an[IBDiplomanTheoryOfKnowledge]
      val coreSuoritukset = suoritus.osasuoritukset.toList.flatten.collect { case s: IBDiplomanCoreSuoritus => s }
      coreSuoritukset.map(_.viimeisinArvosana) should be(List(Some("B"), Some("A")))
    }

    "täydentää koodistojen ja organisaatioiden nimet" in {
      suoritus.result.nimi should be(defined)
      oo.oppilaitos.flatMap(_.nimi) should be(defined)
    }
  }

  "Bilingual diploma, RETAKE" - {
    val oo = converter.convert(rivi("def456"), None).toOption.get
    val osasuoritukset = oo.suoritukset.head.osasuoritukset.toList.flatten

    "saa tuloskoodin B" in {
      oo.suoritukset.head.result.koodiarvo should be("B")
    }

    "säilyttää aiemman tutkintokerran, mutta jättää arvosanattoman oppiaineen pois" in {
      osasuoritukset.map(_.examinationSession) should be(List(IBExaminationSession(year = 2015, month = 11)))
    }

    "kertoo pois jätetystä oppiaineesta varoituksella" in {
      converter.varoitukset(rivi("def456")) should be(List("Oppiaine 100680 History (HL) jätetään pois, koska arvosanan tilalla on N (no grade issued)"))
    }
  }

  "Ilman varoituksia muunnettavalla rivillä" - {
    "ei ole varoituksia" in {
      converter.varoitukset(rivi("abc123")) should be(empty)
    }
  }

  "Arvosanattoman oppiaineen varoitus" - {
    "kertoo Kosken oppiaineen nimen ja kielen, jos IBO:n koodille on vastine" in {
      val alkuperäinen = rivi("abc123")
      val muutettu = alkuperäinen.copy(subjects = alkuperäinen.subjects.map {
        case s if s.code == "112726" => s.copy(grade = "N") // FINNISH A: Literature
        case s if s.code == "100088" => s.copy(code = "100058", grade = "P") // BIOLOGY -> ART HISTORY
        case s => s
      })
      converter.varoitukset(muutettu) should be(List(
        "Oppiaine 112726 Language A: literature, suomi (HL) jätetään pois, koska arvosanan tilalla on N (no grade issued)",
        "Oppiaine 100058 (SL) jätetään pois, koska arvosanan tilalla on P (pending)",
      ))
    }
  }

  "Extended essay, jonka aineelle ei ole vastinetta Koskessa" - {
    "tuodaan ilman ainetta, ja siitä annetaan varoitus" in {
      val alkuperäinen = rivi("abc123")
      // WELSH A
      val muutettu = alkuperäinen.copy(subjects = alkuperäinen.subjects.map(s => if (s.level == "EE") s.copy(code = "112783") else s))
      val oo = converter.convert(muutettu, None).toOption.get
      val ee = coreOppiaineet(oo).head.asInstanceOf[IBDiplomanExtendedEssay]
      ee.tunniste.koodiarvo should be("EE")
      ee.aine should be(None)
      converter.varoitukset(muutettu) should be(List("Extended essayn aineelle 112783 ei ole vastinetta Koskessa, joten aine jätetään pois"))
    }
  }

  "Ei tuotavat rivit" - {
    "CATEGORY COURSE hylätään" in {
      converter.convert(rivi("xyz999"), None) should be(Left(IbisKonversiovirhe("xyz999", List("CATEGORY-arvoa COURSE ei tuoda Koskeen"))))
    }

    "failed diploma hylätään" in {
      val failedDiploma = rivi("abc123").copy(resultCode = IbisResultCode.FailedDiploma)
      converter.convert(failedDiploma, None) should be(Left(IbisKonversiovirhe("abc123", List("Tuloskoodia 'F' ei tuoda Koskeen"))))
    }

    "oppiaine, jolle ei ole vastinetta Koskessa, hylkää koko rivin" in {
      val alkuperäinen = rivi("abc123")
      // BIOLOGY -> ART HISTORY
      val muutettu = alkuperäinen.copy(subjects = alkuperäinen.subjects.map(s => if (s.code == "100088") s.copy(code = "100058") else s))
      converter.convert(muutettu, None) should be(Left(IbisKonversiovirhe("abc123", List("IBO:n oppiaineelle 100058 ei ole vastinetta Koskessa"))))
    }

    "rivin kaikki virheet kerätään" in {
      val alkuperäinen = rivi("abc123")
      val muutettu = alkuperäinen.copy(subjects = alkuperäinen.subjects.map {
        case s if s.code == "100088" => s.copy(code = "100058", grade = "X") // BIOLOGY -> ART HISTORY
        case s if s.code == "100452" => s.copy(code = "100657") // PHYSICS -> REF PROJECT
        case s if s.level == "TK" => s.copy(grade = "X")
        case s => s
      })
      converter.convert(muutettu, None) should be(Left(IbisKonversiovirhe("abc123", List(
        "IBO:n oppiaineelle 100058 ei ole vastinetta Koskessa",
        "Koodiarvoa 'X' ei löydy koodistosta arviointiasteikkoib",
        "IBO:n oppiaineelle 100657 ei ole vastinetta Koskessa",
        "Koodiarvoa 'X' ei löydy koodistosta arviointiasteikkocorerequirementsib",
      ))))
    }

    "toistuva virhe kerrotaan vain kerran" in {
      val alkuperäinen = rivi("abc123")
      val muutettu = alkuperäinen.copy(month = "JUNE", subjects = alkuperäinen.subjects.map(_.copy(month = "JUNE")))
      converter.convert(muutettu, None) should be(Left(IbisKonversiovirhe("abc123", List("Tuntematon tutkintokerran kuukausi JUNE"))))
    }
  }

  "Validoinnin virheistä" - {
    "saadaan kaikki syyt" in {
      val status = HttpStatus.fold(KoskiErrorCategory.badRequest("Ensimmäinen virhe"), KoskiErrorCategory.badRequest("Toinen virhe"))
      IbisKonversiovirhe.syyt(status) should be(List("Ensimmäinen virhe", "Toinen virhe"))
    }
  }

  "Diploma, jossa on kielioppiaineita usealla kielellä" - {
    val oo = converter.convert(rivi("ghi789"), None).toOption.get
    val oppiaineet = oo.suoritukset.head.osasuoritukset.toList.flatten.collect { case s: IBDiplomanOppiaineenSuoritus => s }

    "saa kielioppiaineille kielen" in {
      oppiaineet.map(_.koulutusmoduuli).collect {
        case k: IBDiplomanKieliOppiaine => (k.tunniste.koodiarvo, k.kieli.koodiarvo)
      } should be(List(("A2", "EN"), ("B", "NO"), ("AB", "JA")))
    }

    "säilyttää aiemmalla tutkintokerralla suoritetun oppiaineen tutkintokerran" in {
      oppiaineet.find(_.koulutusmoduuli.tunniste.koodiarvo == "B").map(_.examinationSession) should be(Some(IBExaminationSession(year = 2015, month = 5)))
    }

    "kielioppiaineesta kirjoitetun extended essayn aine saa kielen" in {
      val ee = coreOppiaineet(oo).collectFirst { case ee: IBDiplomanExtendedEssay => ee }.get
      val aine = ee.aine.get.asInstanceOf[IBDiplomanKieliOppiaine]
      aine.tunniste.koodiarvo should be("B")
      aine.kieli.koodiarvo should be("EN")
      aine.taso should be(None)
    }
  }

  "Vahvistus- ja valmistumispäivä" - {
    val lastChangeDate = LocalDate.of(2017, 1, 5)
    val olemassaOleva = ExamplesIBDiploma.opiskeluoikeus.copy(oid = Some("1.2.246.562.15.12345678901"))
    def päivät(oo: IBDiplomaOpiskeluoikeus) = (oo.suoritukset.head.vahvistus.map(_.päivä), oo.tila.opiskeluoikeusjaksot.map(_.alku))

    "ovat LAST CHANGE DATE" in {
      val oo = converter.convert(rivi("abc123").copy(lastChangeDate = Some(lastChangeDate)), None).toOption.get
      päivät(oo) should be((Some(lastChangeDate), List(lastChangeDate)))
    }

    "DIPLOMA-rivi korvaa olemassa olevan diploman päivät" in {
      val oo = converter.convert(rivi("abc123").copy(lastChangeDate = Some(lastChangeDate)), Some(olemassaOleva)).toOption.get
      päivät(oo) should be((Some(lastChangeDate), List(lastChangeDate)))
    }

    "RETAKE-rivi säilyttää olemassa olevan diploman päivät, mutta muut tiedot tulevat riviltä" in {
      val korotus = rivi("def456").copy(lastChangeDate = Some(lastChangeDate), month = "NOVEMBER")
      val oo = converter.convert(korotus, Some(olemassaOleva)).toOption.get
      päivät(oo) should be((Some(ExamplesIBDiploma.vahvistuspäivä), List(ExamplesIBDiploma.vahvistuspäivä)))
      oo.suoritukset.head.examinationSession should be(IBExaminationSession(year = 2016, month = 11))
      oo.suoritukset.head.result.koodiarvo should be("B")
    }

    "RETAKE-rivi ilman olemassa olevaa diplomaa saa päivät LAST CHANGE DATEsta" in {
      val oo = converter.convert(rivi("def456").copy(lastChangeDate = Some(lastChangeDate)), None).toOption.get
      päivät(oo) should be((Some(lastChangeDate), List(lastChangeDate)))
    }

    "rivi ilman LAST CHANGE DATEa hylätään" in {
      converter.convert(rivi("abc123").copy(lastChangeDate = None), None) should be(
        Left(IbisKonversiovirhe("abc123", List("LAST CHANGE DATE puuttuu")))
      )
    }
  }

  "Retake" - {
    def retake(record: IbisRecord, olemassaOlevaDiploma: Option[IBDiplomaOpiskeluoikeus]): Option[Boolean] =
      converter.convert(record, olemassaOlevaDiploma).toOption.map(_.suoritukset.head.retake)

    def tallennettu(record: IbisRecord): IBDiplomaOpiskeluoikeus =
      converter.convert(record, None).toOption.get.copy(oid = Some("1.2.246.562.15.12345678901"))

    "DIPLOMA-rivistä false" in {
      retake(rivi("abc123"), None) should be(Some(false))
    }

    "RETAKE-rivi päivittää DIPLOMA-riviltä tuodun diploman trueksi" in {
      retake(rivi("def456"), Some(tallennettu(rivi("abc123")))) should be(Some(true))
    }

    "RETAKE-rivistä true, vaikka olemassa olevaa diplomaa ei ole" in {
      retake(rivi("def456"), None) should be(Some(true))
    }

    "DIPLOMA-rivi päivittää RETAKE-riviltä tuodun diploman falseksi" in {
      retake(rivi("abc123"), Some(tallennettu(rivi("def456")))) should be(Some(false))
    }
  }

  "Additional subject" - {
    def osasuoritukset(record: IbisRecord): List[IBDiplomanOsasuoritus] =
      converter.convert(record, None).toOption.get.suoritukset.head.osasuoritukset.toList.flatten

    "muunnetaan omaksi osasuoritukseksi tasoineen ja arvosanoineen" in {
      osasuoritukset(rivi("def456")).map {
        case s: IBDiplomanAdditionalSubjectSuoritus => (s.koulutusmoduuli.tunniste.koodiarvo, s.koulutusmoduuli.taso.map(_.koodiarvo), s.viimeisinArvosana)
        case muu => fail(s"Odotettiin additional subjectia: $muu")
      } should be(List(("BIO", Some("SL"), Some("5"))))
    }

    "muut oppiaineet muunnetaan oppiaineen suorituksiksi" in {
      osasuoritukset(rivi("abc123")).collect { case s: IBDiplomanAdditionalSubjectSuoritus => s } should be(empty)
    }
  }
}
