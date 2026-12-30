package fi.oph.koski.api.oppijavalidation

import com.typesafe.config.ConfigFactory
import fi.oph.koski.{KoskiApplicationForTests, KoskiHttpSpec}
import fi.oph.koski.api.misc.PutOpiskeluoikeusTestMethods
import fi.oph.koski.documentation.AhvenanmaanAmmatillinenExampleData
import fi.oph.koski.documentation.AhvenanmaanAmmatillinenExampleData._
import fi.oph.koski.documentation.AmmatillinenExampleData
import fi.oph.koski.documentation.AmmatillinenExampleData.{lisätietoOsaamistavoitteet, stadinAmmattiopisto, stadinToimipiste}
import fi.oph.koski.documentation.ExampleData.{opiskeluoikeusLäsnä, ruotsinKieli}
import fi.oph.koski.eperusteetvalidation.{EPerusteetFiller, EPerusteisiinPerustuvaValidator}
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.{ErrorMatcher, KoskiErrorCategory}
import fi.oph.koski.koskiuser.{AccessType, KoskiSpecificSession, MockUsers, UserWithPassword}
import fi.oph.koski.localization.LocalizedStringImplicits._
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema._
import fi.oph.koski.validation.KoskiValidator
import org.json4s.{JArray, JObject, JString, JValue, jvalue2monadic}
import org.scalatest.freespec.AnyFreeSpec

import java.time.LocalDate.{of => date}

class OppijaValidationAhvenanmaanAmmatillinenSpec
  extends AnyFreeSpec
  with KoskiHttpSpec
  with PutOpiskeluoikeusTestMethods[AhvenanmaanAmmatillinenOpiskeluoikeus] {

  def tag = implicitly[reflect.runtime.universe.TypeTag[AhvenanmaanAmmatillinenOpiskeluoikeus]]

  override def defaultOpiskeluoikeus = AhvenanmaanAmmatillinenExampleData.opiskeluoikeus

  private val korotettu = Some(Koodistokoodiviite("korotettu", "ammatillisensuorituksenkorotus"))

  private def keskeneräinen(päätasonSuoritus: AhvenanmaanAmmatillinenPäätasonSuoritus) = AhvenanmaanAmmatillinenOpiskeluoikeus(
    oppilaitos = Some(ålandsYrkesgymnasium),
    tila = AhvenanmaanAmmatillinenOpiskeluoikeudenTila(List(
      AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2025, 8, 15), opiskeluoikeusLäsnä)
    )),
    suoritukset = List(päätasonSuoritus)
  )

  private def osittainen(osat: List[AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanSuoritus]) = keskeneräinen(AhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus(
    koulutusmoduuli = ajoneuvoalanPerustutkinto,
    toimipiste = ålandsYrkesgymnasiumToimipiste,
    suorituskieli = ruotsinKieli,
    osasuoritukset = Some(osat)
  ))

  private def tutkinto(osat: List[AhvenanmaanAmmatillisenTutkinnonOsanSuoritus]) = keskeneräinen(AhvenanmaanAmmatillisenTutkinnonSuoritus(
    koulutusmoduuli = ajoneuvoalanPerustutkinto,
    toimipiste = ålandsYrkesgymnasiumToimipiste,
    suorituskieli = ruotsinKieli,
    osasuoritukset = Some(osat)
  ))

  private def osaAlueet(korotettu: Option[Koodistokoodiviite]) =
    matemaattisLuonnontieteellinenOsaaminen.osasuoritukset.map(_.map(_.copy(korotettu = korotettu)))

  "Ahvenanmaan ammatillisen koulutuksen opiskeluoikeus" - {
    "Valmis perustutkinto voidaan tallentaa, ja koulutustoimijaksi tulee Ålands landskapsregering" in {
      setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus) {
        verifyResponseStatusOk()
      }
      lastOpiskeluoikeusByHetu(defaultHenkilö).koulutustoimija.map(_.oid) should equal(Some(MockOrganisaatiot.ålandsLandskapsregering))
    }

    "Tutkinnon osa/osia voidaan tallentaa korotuksena manner-Suomen osasuoritusluokilla" in {
      setupOppijaWithOpiskeluoikeus(osittainen(List(
        MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(
          koulutusmoduuli = ajoneuvonHuoltotyöt.koulutusmoduuli,
          tutkinnonOsanRyhmä = ajoneuvonHuoltotyöt.tutkinnonOsanRyhmä,
          toimipiste = ajoneuvonHuoltotyöt.toimipiste,
          arviointi = ajoneuvonHuoltotyöt.arviointi,
          korotettu = korotettu
        ),
        YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(
          koulutusmoduuli = matemaattisLuonnontieteellinenOsaaminen.koulutusmoduuli,
          tutkinnonOsanRyhmä = matemaattisLuonnontieteellinenOsaaminen.tutkinnonOsanRyhmä,
          toimipiste = matemaattisLuonnontieteellinenOsaaminen.toimipiste,
          arviointi = matemaattisLuonnontieteellinenOsaaminen.arviointi,
          osasuoritukset = osaAlueet(korotettu)
        ),
        AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
          koulutusmoduuli = JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa(),
          osasuoritukset = Some(List(MuidenOpintovalmiuksiaTukevienOpintojenSuoritus(
            koulutusmoduuli = PaikallinenOpintovalmiuksiaTukevaOpinto(PaikallinenKoodi("htm", "Hoitotarpeen määrittäminen"), "Hoitotarpeen määrittäminen"),
            arviointi = arviointi("4", date(2025, 5, 20)),
            korotettu = korotettu
          )))
        )
      ))) {
        verifyResponseStatusOk()
      }
    }

    "Korotuksen yhteisen tutkinnon osan laajuuden ei tarvitse vastata osa-alueita ilman linkitystä alkuperäiseen opiskeluoikeuteen" in {
      def vainMatematiikka(korotus: Option[Koodistokoodiviite]) = YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(
        koulutusmoduuli = matemaattisLuonnontieteellinenOsaaminen.koulutusmoduuli,
        tutkinnonOsanRyhmä = matemaattisLuonnontieteellinenOsaaminen.tutkinnonOsanRyhmä,
        toimipiste = matemaattisLuonnontieteellinenOsaaminen.toimipiste,
        arviointi = matemaattisLuonnontieteellinenOsaaminen.arviointi,
        osasuoritukset = osaAlueet(korotus).map(_.filter(_.koulutusmoduuli.tunniste.koodiarvo == "MLMA").take(1))
      )
      List("korotettu", "korotuksenyritys").foreach { merkintä =>
        setupOppijaWithOpiskeluoikeus(osittainen(List(vainMatematiikka(Some(Koodistokoodiviite(merkintä, "ammatillisensuorituksenkorotus")))))) {
          verifyResponseStatusOk()
        }
      }
      setupOppijaWithOpiskeluoikeus(osittainen(List(vainMatematiikka(None)))) {
        verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.laajuudet.osasuoritustenLaajuuksienSumma, ".*ei vastaa osa-alueiden laajuuksien summaa.*".r))
      }
    }

    "Koko tutkinnon suorituksella osa-alueen korotettu-kenttää ei sallita" in {
      setupOppijaWithOpiskeluoikeus(tutkinto(List(matemaattisLuonnontieteellinenOsaaminen.copy(osasuoritukset = osaAlueet(korotettu))))) {
        verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*korotettu.*".r))
      }
    }

    "Tilaa loma ei sallita" in {
      val lomalla = keskeneräinen(perustutkinnonSuoritus.copy(vahvistus = None)).copy(
        tila = AhvenanmaanAmmatillinenOpiskeluoikeudenTila(List(
          AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2025, 8, 15), opiskeluoikeusLäsnä),
          AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2025, 10, 1), Koodistokoodiviite("loma", "koskiopiskeluoikeudentila"))
        ))
      )
      setupOppijaWithOpiskeluoikeus(lomalla) {
        verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*enumValueMismatch.*".r))
      }
    }

    "Manner-Suomen ammatillisen koulutuksen validoinnit ovat käytössä" - {
      "Opiskeluoikeudella voi olla vain yksi päätason suoritus" in {
        val kaksiSuoritusta = tutkinto(Nil)
        setupOppijaWithOpiskeluoikeus(kaksiSuoritusta.copy(suoritukset = kaksiSuoritusta.suoritukset ++ osittainen(Nil).suoritukset)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.useampiPäätasonSuoritus())
        }
      }

      "Valmiilla perustutkinnolla pitää olla keskiarvo" in {
        setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus.copy(suoritukset = List(perustutkinnonSuoritus.copy(keskiarvo = None)))) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.valmiillaSuorituksellaPitääOllaKeskiarvo())
        }
      }

      "Tutkinnon osan arvosana ei voi olla hylätty" in {
        val hylätty = ajoneuvonHuoltotyöt.copy(arviointi = Some(List(AmmatillinenArviointi(Koodistokoodiviite("Hylätty", "arviointiasteikkoammatillinenhyvaksyttyhylatty"), date(2025, 5, 20)))))
        setupOppijaWithOpiskeluoikeus(tutkinto(List(hylätty))) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.arviointi.epäsopivaArvosana, ".*arvosana ei voi olla hylätty".r))
        }
      }

      "Perustutkinnon tutkinnon osalla pitää olla tutkinnon osan ryhmä" in {
        setupOppijaWithOpiskeluoikeus(tutkinto(List(ajoneuvonHuoltotyöt.copy(tutkinnonOsanRyhmä = None)))) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.rakenne.tutkinnonOsanRyhmäPuuttuu, ".*puuttuu tutkinnonosan ryhmä.*".r))
        }
      }

      "Valmiin perustutkinnon yhteisten tutkinnon osien laajuus on vähintään 35 osaamispistettä" in {
        val ilmanYhteiskuntaJaTyöelämäosaamista = perustutkinnonSuoritus.copy(osasuoritukset = perustutkinnonSuoritus.osasuoritukset.map(_.filterNot(_ == yhteiskuntaJaTyöelämäosaaminen)))
        setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus.copy(suoritukset = List(ilmanYhteiskuntaJaTyöelämäosaamista))) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.laajuudet.osasuoritustenLaajuuksienSumma, ".*yhteisten tutkinnon osien laajuuden tulee olla vähintään 35".r))
        }
      }

      "Oppisopimusta ei voi merkitä osaamisen hankkimistavaksi ilman työnantajaa" in {
        val oppisopimus = OsaamisenHankkimistapajakso(date(2025, 8, 15), None, OsaamisenHankkimistapaIlmanLisätietoja(Koodistokoodiviite("oppisopimus", "osaamisenhankkimistapa")))
        val suoritus = tutkinto(Nil).suoritukset.collect { case s: AhvenanmaanAmmatillisenTutkinnonSuoritus => s.copy(osaamisenHankkimistavat = Some(List(oppisopimus))) }.head
        setupOppijaWithOpiskeluoikeus(keskeneräinen(suoritus)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.rakenne.deprekoituOsaamisenHankkimistapa())
        }
      }

      "Katsotaan eronneeksi -tilaa ei voi asettaa, jos päätason suoritus on vahvistettu" in {
        val eronnut = defaultOpiskeluoikeus.copy(tila = AhvenanmaanAmmatillinenOpiskeluoikeudenTila(List(
          AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2023, 8, 15), opiskeluoikeusLäsnä),
          AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2026, 6, 1), Koodistokoodiviite("katsotaaneronneeksi", "koskiopiskeluoikeudentila"))
        )))
        setupOppijaWithOpiskeluoikeus(eronnut) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.tila.tilaEronnutTaiKatsotaanEronneeksiVaikkaVahvistettuPäätasonSuoritus())
        }
      }

      "Uusiin tutkinnon perusteisiin siirtyneen opiskeluoikeuden pitää päättyä katsotaan eronneeksi -tilaan" in {
        val siirtynyt = tutkinto(Nil).copy(lisätiedot = Some(AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot(siirtynytUusiinTutkinnonPerusteisiin = Some(true))))
        setupOppijaWithOpiskeluoikeus(siirtynyt) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.tila.eiPäättävääTilaa, ".*siirtynyt uusiin tutkinnon perusteisiin.*".r))
        }
      }

      "Päällekkäinen opiskeluoikeus samaan tutkintoon sallitaan vain eri perusteella" in {
        val ensimmäinen = tutkinto(Nil)
        setupOppijaWithOpiskeluoikeus(ensimmäinen) {
          verifyResponseStatusOk()
        }
        postOpiskeluoikeus(ensimmäinen) {
          verifyResponseStatus(409, KoskiErrorCategory.conflict.exists())
        }
        val eriPerusteella = keskeneräinen(AhvenanmaanAmmatillisenTutkinnonSuoritus(
          koulutusmoduuli = AmmatillinenExampleData.autoalanPerustutkinto,
          toimipiste = ålandsYrkesgymnasiumToimipiste,
          suorituskieli = ruotsinKieli
        ))
        postOpiskeluoikeus(eriPerusteella) {
          verifyResponseStatusOk()
        }
      }

      "Tallennuksesta puuttuvaa valmista päätason suoritusta ei palauteta, joten tutkinnon vaihto hylätään" in {
        setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus) {
          verifyResponseStatusOk()
        }
        val toinenTutkinto = keskeneräinen(AhvenanmaanAmmatillisenTutkinnonSuoritus(
          koulutusmoduuli = AmmatillinenExampleData.tietoJaViestintäTekniikanPerustutkinto,
          toimipiste = ålandsYrkesgymnasiumToimipiste,
          suorituskieli = ruotsinKieli
        )).copy(
          oid = lastOpiskeluoikeusByHetu(defaultHenkilö).oid,
          tila = AhvenanmaanAmmatillinenOpiskeluoikeudenTila(List(AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2023, 8, 15), opiskeluoikeusLäsnä)))
        )
        putOpiskeluoikeus(toinenTutkinto) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.muutettuSuoritustapaaTaiTutkintokoodia())
        }
        lastOpiskeluoikeusByHetu(defaultHenkilö).suoritukset.map(_.koulutusmoduuli.tunniste.koodiarvo) should equal(List("351301"))
      }
    }

    "Tunnustettua osaamista ei voi merkitä rahoituksen piirissä olevaksi" in {
      def tunnustettu(rahoituksenPiirissä: Boolean) = tutkinto(List(ajoneuvonHuoltotyöt.copy(
        tunnustettu = Some(OsaamisenTunnustaminen(osaaminen = None, selite = "Tunnustettu aiemmasta tutkinnosta", rahoituksenPiirissä = rahoituksenPiirissä))
      )))
      setupOppijaWithOpiskeluoikeus(tunnustettu(rahoituksenPiirissä = true)) {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.rahoituksenPiirissäAhvenanmaalla())
      }
      setupOppijaWithOpiskeluoikeus(tunnustettu(rahoituksenPiirissä = false)) {
        verifyResponseStatusOk()
      }
    }

    "Lukio-opinnot" - {
      val lukioOpinto = AhvenanmaanLukioOpintojenSuoritus(
        koulutusmoduuli = AhvenanmaanPaikallinenLukionOpinto(PaikallinenKoodi("HUTH", "Högskoleförberedande studier"), "Högskoleförberedande utbildningshelhet", Some(LaajuusOsaamispisteissä(5))),
        arviointi = arviointi("4", date(2025, 12, 12))
      )
      val mannerSuomenLukioOpinto = LukioOpintojenSuoritus(
        koulutusmoduuli = PaikallinenLukionOpinto(PaikallinenKoodi("HUTH", "Högskoleförberedande studier"), "Högskoleförberedande utbildningshelhet", Some(LaajuusOsaamispisteissä(5)), perusteenDiaarinumero = "OPH-2263-2019"),
        arviointi = arviointi("4", date(2025, 12, 12)),
        tyyppi = Koodistokoodiviite("ammatillinenlukionopintoja", "suorituksentyyppi")
      )
      def tutkinnonLukioOpinnot(opinnot: List[AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus]) =
        AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(koulutusmoduuli = JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa(), osasuoritukset = Some(opinnot))
      def osittaisenLukioOpinnot(opinnot: List[AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus]) =
        AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(koulutusmoduuli = JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa(), osasuoritukset = Some(opinnot))
      // Luokkahierarkia ei salli väärän alueen lukio-opintoa, joten virheelliset tapaukset muokataan JSONiin.
      val lukioOpinnonDiaarinumero = "OPH-2263-2019"
      def lukioOpinnollePerusteenDiaarinumero(oo: Opiskeluoikeus): JValue = makeOppija(defaultHenkilö, List(oo)).transformField {
        case ("koulutusmoduuli", km: JObject) if km \ "tunniste" \ "koodiarvo" == JString("HUTH") =>
          ("koulutusmoduuli", JObject(km.obj :+ ("perusteenDiaarinumero" -> JString(lukioOpinnonDiaarinumero))))
      }
      def lukioOpinnoltaPoisPerusteenDiaarinumero(oo: Opiskeluoikeus): JValue = makeOppija(defaultHenkilö, List(oo)).removeField {
        case ("perusteenDiaarinumero", JString(diaarinumero)) => diaarinumero == lukioOpinnonDiaarinumero
        case _ => false
      }
      def tallennettujenLukioOpintojenLuokat = lastOpiskeluoikeusByHetu(defaultHenkilö).suoritukset.flatMap(_.rekursiivisetOsasuoritukset).collect {
        case s @ (_: AhvenanmaanLukioOpintojenSuoritus | _: LukioOpintojenSuoritus) => s.getClass.getSimpleName
      }

      "Tallennetaan ilman perusteen diaarinumeroa Ahvenanmaan luokkana" in {
        setupOppijaWithOpiskeluoikeus(tutkinto(List(tutkinnonLukioOpinnot(List(lukioOpinto))))) {
          verifyResponseStatusOk()
        }
        tallennettujenLukioOpintojenLuokat should equal(List("AhvenanmaanLukioOpintojenSuoritus"))
        setupOppijaWithOpiskeluoikeus(osittainen(List(osittaisenLukioOpinnot(List(lukioOpinto))))) {
          verifyResponseStatusOk()
        }
        tallennettujenLukioOpintojenLuokat should equal(List("AhvenanmaanLukioOpintojenSuoritus"))
      }

      "Perusteen diaarinumeroa ei hyväksytä" in {
        putOppija(lukioOpinnollePerusteenDiaarinumero(tutkinto(List(tutkinnonLukioOpinnot(List(lukioOpinto)))))) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*perusteenDiaarinumero.*unexpectedProperty.*".r))
        }
        putOppija(lukioOpinnollePerusteenDiaarinumero(osittainen(List(osittaisenLukioOpinnot(List(lukioOpinto)))))) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*perusteenDiaarinumero.*unexpectedProperty.*".r))
        }
      }

      "Manner-Suomen opiskeluoikeudella lukio-opinto ilman perusteen diaarinumeroa hylätään edelleen" in {
        val mannerSuomenOpiskeluoikeus = AmmatillinenExampleData.opiskeluoikeus(
          tutkinto = AmmatillinenExampleData.autoalanPerustutkinnonSuoritus().copy(suoritustapa = AmmatillinenExampleData.suoritustapaReformi),
          osat = Some(List(AmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
            koulutusmoduuli = JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa(),
            osasuoritukset = Some(List(mannerSuomenLukioOpinto))
          )))
        )
        putOppija(lukioOpinnoltaPoisPerusteenDiaarinumero(mannerSuomenOpiskeluoikeus)) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*perusteenDiaarinumero.*missingProperty.*".r))
        }
      }

      "Skeemassa manner-Suomen ammatillisen koulutuksen rakenteessa ei ole Ahvenanmaan luokkia eikä päinvastoin" in {
        val määrittelyt = KoskiSchema.schemaJson \ "definitions"
        // tunnustettu.osaaminen voi olla minkä tahansa koulutuksen suoritus, joten sitä ei käydä läpi.
        def viittaukset(json: JValue): List[String] = json match {
          case JObject(kentät) => kentät.flatMap {
            case ("tunnustettu", _) => Nil
            case ("$ref", JString(viittaus)) => List(viittaus.stripPrefix("#/definitions/"))
            case (_, arvo) => viittaukset(arvo)
          }
          case JArray(arvot) => arvot.flatMap(viittaukset)
          case _ => Nil
        }
        def saavutettavat(käsiteltävät: List[String], löydetyt: Set[String]): Set[String] = käsiteltävät match {
          case Nil => löydetyt
          case seuraava :: muut =>
            val uudet = viittaukset(määrittelyt \ seuraava).distinct.filterNot(löydetyt)
            saavutettavat(uudet ++ muut, löydetyt ++ uudet)
        }

        val mannerSuomi = saavutettavat(List("ammatillinenopiskeluoikeus"), Set("ammatillinenopiskeluoikeus"))
        val ahvenanmaa = saavutettavat(List("ahvenanmaanammatillinenopiskeluoikeus"), Set("ahvenanmaanammatillinenopiskeluoikeus"))
        mannerSuomi should contain("lukioopintojensuoritus")
        ahvenanmaa should contain("ahvenanmaanlukioopintojensuoritus")
        mannerSuomi.filter(_.startsWith("ahvenanmaan")) should be(empty)
        ahvenanmaa should contain noneOf(
          "lukioopintojensuoritus",
          "ammatillisentutkinnonosanjatkoopintovalmiuksiatukevienopintojensuoritus",
          "osittaisenammatillisentutkinnonosanjatkoopintovalmiuksiatukevienopintojensuoritus"
        )
      }
    }

    "Tutkinto validoidaan ePerusteita vasten" - {
      "Koulutustyyppi päätellään perusteesta" in {
        setupOppijaWithOpiskeluoikeus(tutkinto(Nil)) {
          verifyResponseStatusOk()
        }
        lastOpiskeluoikeusByHetu(defaultHenkilö).suoritukset.head.koulutusmoduuli match {
          case k: AmmatillinenTutkintoKoulutus => k.koulutustyyppi.map(_.koodiarvo) should equal(Some("1"))
          case k => fail(s"Odottamaton koulutusmoduuli $k")
        }
      }

      "Peruste, jota ei löydy ePerusteista, hylätään" in {
        val tuntemattomallaDiaarinumerolla = AhvenanmaanAmmatillisenTutkinnonSuoritus(
          koulutusmoduuli = ajoneuvoalanPerustutkinto.copy(perusteenDiaarinumero = Some("ÅLR-TESTI/1")),
          toimipiste = ålandsYrkesgymnasiumToimipiste,
          suorituskieli = ruotsinKieli
        )
        setupOppijaWithOpiskeluoikeus(keskeneräinen(tuntemattomallaDiaarinumerolla)) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.rakenne.tuntematonDiaari, ".*ÅLR-TESTI/1.*".r))
        }
      }

      "Tutkinnon osa, jota ei ole perusteen rakenteessa, hylätään" in {
        val autoalanTutkinnonOsa = ajoneuvonHuoltotyöt.copy(koulutusmoduuli = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite("100016", "tutkinnonosat"), pakollinen = true, Some(LaajuusOsaamispisteissä(25))))
        setupOppijaWithOpiskeluoikeus(tutkinto(List(autoalanTutkinnonOsa))) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.rakenne.tuntematonTutkinnonOsa, ".*ei löydy tutkintorakenteesta.*".r))
        }
      }
    }

    "Oppilaitoksen kotipaikan on oltava Ahvenanmaalla" - {
      val mannersuomalaisellaToimipisteellä = defaultOpiskeluoikeus.copy(
        suoritukset = List(perustutkinnonSuoritus.copy(toimipiste = stadinToimipiste))
      )

      "manner-suomalainen oppilaitos" in {
        setupOppijaWithOpiskeluoikeus(mannersuomalaisellaToimipisteellä.copy(oppilaitos = Some(stadinAmmattiopisto))) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.organisaatio.eiAhvenanmaalainenOppilaitos())
        }
      }

      "toimipisteestä päätelty manner-suomalainen oppilaitos" in {
        setupOppijaWithOpiskeluoikeus(mannersuomalaisellaToimipisteellä.copy(oppilaitos = None)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.organisaatio.eiAhvenanmaalainenOppilaitos())
        }
      }
    }

    "Ahvenanmaalaiseen oppilaitokseen ei voi tallentaa manner-Suomen ammatillista koulutusta" - {
      val mannerSuomenAmmatillinen = AmmatillinenExampleData.perustutkintoOpiskeluoikeusKesken(ålandsYrkesgymnasium, ålandsYrkesgymnasiumToimipiste)

      "ahvenanmaalainen oppilaitos" in {
        setupOppijaWithOpiskeluoikeus(mannerSuomenAmmatillinen) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.organisaatio.ahvenanmaalainenOppilaitos())
        }
      }

      "toimipisteestä päätelty ahvenanmaalainen oppilaitos" in {
        setupOppijaWithOpiskeluoikeus(mannerSuomenAmmatillinen.copy(oppilaitos = None)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.organisaatio.ahvenanmaalainenOppilaitos())
        }
      }
    }

    "Perusteen nimi täydennetään ePerusteista, ja siirretty nimi korvataan" in {
      val koulutus = AmmatillinenExampleData.autoalanPerustutkinto.copy(perusteenNimi = Some(Finnish("Siirretty nimi")))
      val suoritukset = List(
        AhvenanmaanAmmatillisenTutkinnonSuoritus(koulutusmoduuli = koulutus, toimipiste = ålandsYrkesgymnasiumToimipiste, suorituskieli = ruotsinKieli),
        AhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus(koulutusmoduuli = koulutus, toimipiste = ålandsYrkesgymnasiumToimipiste, suorituskieli = ruotsinKieli)
      )
      suoritukset.foreach { suoritus =>
        setupOppijaWithOpiskeluoikeus(keskeneräinen(suoritus)) {
          verifyResponseStatusOk()
        }
        lastOpiskeluoikeusByHetu(defaultHenkilö).suoritukset.head.koulutusmoduuli match {
          case k: AmmatillinenTutkintoKoulutus => k.perusteenNimi.map(_.get("fi")) should equal(Some("Autoalan perustutkinto"))
          case k => fail(s"Odottamaton koulutusmoduuli $k")
        }
      }
    }

    "Toiseen tutkintoon liittyvän tutkinnon osan perusteen nimi täydennetään ePerusteista" in {
      val osa = ajoneuvonHuoltotyöt.copy(tutkinto = Some(AmmatillinenTutkintoKoulutus(Koodistokoodiviite("351301", "koulutus"), Some("OPH-2762-2017"))))
      setupOppijaWithOpiskeluoikeus(tutkinto(List(osa))) {
        verifyResponseStatusOk()
      }
      lastOpiskeluoikeusByHetu(defaultHenkilö).suoritukset.head.osasuoritusLista.head match {
        case os: MahdollisestiToiseenTutkintoonLiittyvä => os.tutkinto.flatMap(_.perusteenNimi).map(_.get("fi")) should equal(Some("Autoalan perustutkinto"))
        case os => fail(s"Odottamaton osasuoritus $os")
      }
    }

    "Mukautetun arvioinnin lisätieto piilotetaan käyttäjältä, jolla ei ole luottamuksellisia oikeuksia" in {
      val muuLisätieto = AmmatillisenTutkinnonOsanLisätieto(Koodistokoodiviite("muu", "ammatillisentutkinnonosanlisatieto"), "Muu lisätieto")
      val lisätiedoilla = defaultOpiskeluoikeus.copy(suoritukset = List(perustutkinnonSuoritus.copy(
        osasuoritukset = perustutkinnonSuoritus.osasuoritukset.map(_.map {
          case s if s == ajoneuvonHuoltotyöt => ajoneuvonHuoltotyöt.copy(lisätiedot = Some(List(lisätietoOsaamistavoitteet, muuLisätieto)))
          case s => s
        })
      )))
      setupOppijaWithOpiskeluoikeus(lisätiedoilla) {
        verifyResponseStatusOk()
      }

      def lisätiedot(user: UserWithPassword) =
        lastOpiskeluoikeus(KoskiSpecificMockOppijat.eero.oid, user).suoritukset.head.osasuoritusLista.flatMap {
          case s: AmmatillisenTutkinnonOsanLisätiedollinen => s.lisätiedot.toList.flatten.map(_.tunniste.koodiarvo)
          case _ => Nil
        }

      lisätiedot(MockUsers.paakayttaja) should equal(List("mukautettu", "muu"))
      lisätiedot(MockUsers.viranomainenGlobaaliKatselija) should equal(List("muu"))
    }

    "Tuotantokonfiguraatio estää tallennuksen disabledPäätasonSuoritusLuokat-asetuksella" in {
      implicit val session: KoskiSpecificSession = KoskiSpecificSession.systemUser
      implicit val accessType: AccessType.Value = AccessType.write
      val mockConfig = ConfigFactory.parseString(
        """
          features = {
            disabledPäätasonSuoritusTyypit = []
            disabledPäätasonSuoritusLuokat = [
              AhvenanmaanAmmatillisenTutkinnonSuoritus
              AhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus
            ]
            disabledOsasuoritusTyypit = []
          }
        """.stripMargin)
      val config = KoskiApplicationForTests.config.withoutPath("features").withFallback(mockConfig)
      val validator = new KoskiValidator(
        KoskiApplicationForTests.organisaatioRepository,
        KoskiApplicationForTests.possu,
        KoskiApplicationForTests.henkilöRepository,
        new EPerusteisiinPerustuvaValidator(
          KoskiApplicationForTests.ePerusteet,
          KoskiApplicationForTests.tutkintoRepository,
          KoskiApplicationForTests.koodistoViitePalvelu,
          config
        ),
        KoskiApplicationForTests.ePerusteetLops2019Validator,
        new EPerusteetFiller(
          KoskiApplicationForTests.ePerusteet,
          KoskiApplicationForTests.tutkintoRepository,
          KoskiApplicationForTests.koodistoViitePalvelu
        ),
        KoskiApplicationForTests.validatingAndResolvingExtractor,
        KoskiApplicationForTests.suostumuksenPeruutusService,
        KoskiApplicationForTests.koodistoViitePalvelu,
        config,
        KoskiApplicationForTests.validationContext,
      )

      val opiskelija = oppija(KoskiSpecificMockOppijat.ahvenanmaanAmmattiopiskelija.oid)
      validator.updateFieldsAndValidateAsJson(opiskelija).swap.toOption.get should equal(
        KoskiErrorCategory.notImplemented("Päätason suorituksen luokka AhvenanmaanAmmatillisenTutkinnonSuoritus ei ole käytössä tässä ympäristössä")
      )
    }
  }
}
