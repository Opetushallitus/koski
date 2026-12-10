package fi.oph.koski.raportit


import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.api.misc.OpiskeluoikeusTestMethods
import fi.oph.koski.koskiuser.UserWithPassword
import fi.oph.koski.organisaatio.MockOrganisaatiot._
import fi.oph.koski.koskiuser.MockUsers._
import fi.oph.koski.organisaatio.Organisaatiotyyppi
import fi.oph.koski.raportointikanta.RaportointikantaTestMethods
import org.json4s.JArray
import org.json4s.jackson.JsonMethods
import org.scalatest.BeforeAndAfterAll
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class RaportitServletSpec extends AnyFreeSpec with RaportointikantaTestMethods with OpiskeluoikeusTestMethods with Matchers with BeforeAndAfterAll {

  override protected def beforeAll(): Unit = {
    super.beforeAll()
    reloadRaportointikanta()
  }

  "Mahdolliset raportit -API" - {

    "Oppilaitoksen mahdolliset raportit" - {
      "sallii opiskelijavuositiedot ammatilliselle oppilaitokselle" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(AmmatillinenOpiskelijavuositiedot.toString)
        }
      }
      "sallii suoritustietojen tarkistuksen ammatilliselle oppilaitokselle" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(AmmatillinenTutkintoSuoritustietojenTarkistus.toString)
        }
      }
      "sallii muu ammatillisen koulutuksen raportin ammatilliselle oppilaitokselle" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(MuuAmmatillinenKoulutus.toString)
        }
      }
      "sallii topks ammatillisen koulutuksen raportin ammatilliselle oppilaitokselle" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(TOPKSAmmatillinen.toString)
        }
      }
      "sallii tuva perusopetuksen raportin ammatilliselle oppilaitokselle, joka järjestää tuva-koulutusta perusopetuksen järjestämisluvalla" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(TuvaPerusopetuksenOppijaMääräRaportti.toString)
        }
      }
      "sallii tuva perusopetuksen suoritustiedot-raportin ammatilliselle oppilaitokselle" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(TuvaSuoritustietojenTarkistus.toString)
        }
      }
      "sallii suoritustietojen tarkistuksen osittaisista ammatillisista tutkinnoista ammatilliselle oppilaitokselle" in {
        verifyMahdollisetRaportit(stadinAmmattiopisto) { raportit =>
          raportit should contain(AmmatillinenOsittainenSuoritustietojenTarkistus.toString)
        }
      }
      "sallii esiopetuksen raportin esiopetusta järjestävälle oppilaitokselle" in {
        verifyMahdollisetRaportit(jyväskylänNormaalikoulu) { raportit =>
          raportit should contain(EsiopetuksenRaportti.toString)
        }
      }
      "sallii perusopetuksenvuosiluokka raportin perusopetusta järjestävälle oppilaitokselle" in {
        verifyMahdollisetRaportit(jyväskylänNormaalikoulu) { raportit =>
          raportit should contain(PerusopetuksenVuosiluokka.toString)
        }
      }
      "sallii perusopetuksen lisäopetuksen oppijamäärä raportin perusopetuksen lisäopetusta järjestävälle oppilaitokselle" in {
        verifyMahdollisetRaportit(jyväskylänNormaalikoulu) { raportit =>
          raportit should contain(PerusopetuksenLisäopetuksenOppijaMääräRaportti.toString)
        }
      }
      "sallii lukion raportin luki-opetusta järjestävälle oppilaitokselle" in {
        verifyMahdollisetRaportit(jyväskylänNormaalikoulu) { raportit =>
          raportit should contain(LukionSuoritustietojenTarkistus.toString)
        }
      }
      "sallii IB-tutkinnon suoritustietojen raportin IB-tutkinnon suoritusta järjestävälle oppilaitokselle" in {
        verifyMahdollisetRaportit(ressunLukio) { raportit =>
          raportit should contain(IBSuoritustietojenTarkistus.toString)
        }
      }
      "sallii vapaan sivistystyön raportit vapaan sivistystyön oppilaitokselle" in {
        verifyMahdollisetRaportit(varsinaisSuomenKansanopisto) { raportit =>
          raportit should contain allOf(
            JatkuvanOppimisenVapaanSivistystyönRaportti.toString,
            VapaanSivistystyönVapaatavoitteisenKoulutuksenRaportti.toString,
            VapaanSivistystyönOppivelvollisilleSuunnatunKoulutuksenRaportti.toString,
            VapaanSivistystyönOsaamismerkkienRaportti.toString,
          )
        }
      }
    }

      "Käyttäjän mahdolliset raportit" - {
      "Esiopetus-oikeuksilla voi valita vain esiopetuksen raporteista" in {
        verifyMahdollisetRaportit(helsinginKaupunki, helsinginKaupunkiPalvelukäyttäjä) { raportit =>
          raportit.length should be > 1
        }
        verifyMahdollisetRaportit(helsinginKaupunki, user = esiopetusTallentaja) { raportit =>
          raportit should contain theSameElementsAs (List(EsiopetuksenRaportti.toString, EsiopetuksenOppijaMäärienRaportti.toString()))
        }
      }
      "Esiopetus-oikeuksilla voi valita vain esiopetuksen raporteista, vaikka toisessa oppilaitoksessa on oikeus kaikkiin koulutusmuotoihin" in {
        verifyMahdollisetRaportit(helsinginKaupunki, user = helsinkiEsiopetusTallentajaJaNormaalikoulunKatselija) { raportit =>
          raportit should contain theSameElementsAs (List(EsiopetuksenRaportti.toString, EsiopetuksenOppijaMäärienRaportti.toString()))
        }
      }
      "Kunnan kaikkien opiskeluoikeustyyppien oikeuksilla voi valita kotikuntaraportit" in {
        verifyMahdollisetRaportit(helsinginKaupunki, user = helsinkiKatselija) { raportit =>
          raportit should contain allOf (KotikuntalaskelmaRaportti.toString, KunnanOppijatRaportti.toString)
        }
      }
      "Kunnan oppijat näytetään kunnalle, jolla ei ole omia perus- tai esiopetuksen oppilaitoksia" in {
        val pyhtää = KoskiApplicationForTests.organisaatioRepository.getOrganisaatioHierarkia(pyhtäänKunta).get
        val raportit = RaportitAccessResolver(KoskiApplicationForTests)
          .mahdollisetRaporttienTyypitOrganisaatiolle(pyhtää, koulutusmuodot = Map.empty)(pyhtäänTallentaja.toKoskiSpecificSession(KoskiApplicationForTests.käyttöoikeusRepository))
        raportit shouldBe Set(KunnanOppijatRaportti)
      }
      "Kunnan oppijoita ei näytetä koulutustoimijalle, joka ei ole kunta" in {
        verifyMahdollisetRaportit(jyväskylänYliopisto, user = jyväskyläTallentaja) { raportit =>
          raportit should contain(KotikuntalaskelmaRaportti.toString)
          raportit should not contain KunnanOppijatRaportti.toString
        }
      }
      "Muu kuin koulutustoimijana toimiva kunta näytetään vain Kunnan oppijoille ilman alaorganisaatioita" in {
        val pelkkäKunta = KoskiApplicationForTests.organisaatioRepository.getOrganisaatioHierarkia(pyhtäänKunta).get
          .copy(organisaatiotyypit = List(Organisaatiotyyppi.KUNTA))
        val organisaatiot = new RaportitService(KoskiApplicationForTests)
          .getRaportinOrganisatiotJaRaporttiTyypit(List(pelkkäKunta))(pyhtäänTallentaja.toKoskiSpecificSession(KoskiApplicationForTests.käyttöoikeusRepository))
        organisaatiot.map(o => (o.oid, o.raportit, o.children)) shouldBe List((pyhtäänKunta, Set(KunnanOppijatRaportti.toString), Nil))
      }
      "Muuta kuin koulutustoimijana toimivaa kuntaa ei näytetä ilman Kunnan oppijoiden oikeutta" in {
        val pelkkäKunta = KoskiApplicationForTests.organisaatioRepository.getOrganisaatioHierarkia(helsinginKaupunki).get
          .copy(organisaatiotyypit = List(Organisaatiotyyppi.KUNTA))
        new RaportitService(KoskiApplicationForTests)
          .getRaportinOrganisatiotJaRaporttiTyypit(List(pelkkäKunta))(helsinkiIlmanLuottamuksellisiaTietoja.toKoskiSpecificSession(KoskiApplicationForTests.käyttöoikeusRepository)) shouldBe empty
      }
      "Kunnan oppijoita ei näytetä ilman kunnan luottamuksellisten tietojen oikeutta" in {
        verifyMahdollisetRaportit(helsinginKaupunki, user = helsinkiIlmanLuottamuksellisiaTietoja) { raportit =>
          raportit should not contain KunnanOppijatRaportti.toString
        }
      }
      "Raportteja ei näytetä organisaatiolle, jossa ei ole luottamuksellisten tietojen oikeutta" in {
        verifyMahdollisetRaportit(helsinginKaupunki, user = helsinkiIlmanLuottamuksellisiaTietoja) { raportit =>
          raportit shouldBe empty
        }
        verifyMahdollisetRaportit(jyväskylänNormaalikoulu, user = helsinkiIlmanLuottamuksellisiaTietoja) { raportit =>
          raportit should not be empty
        }
      }
      "Ostopalvelu/palveluseteli-valinnan raportit vaativat luottamuksellisten tietojen oikeuden ostavan koulutustoimijan oikeuksissa" in {
        val ostopalvelu = KoskiApplicationForTests.organisaatioService.ostopalveluRootOid
        verifyMahdollisetRaportit(ostopalvelu, user = helsinkiTallentaja) { raportit =>
          raportit should contain theSameElementsAs List(EsiopetuksenRaportti.toString, EsiopetuksenOppijaMäärienRaportti.toString)
        }
        verifyMahdollisetRaportit(ostopalvelu, user = helsinkiIlmanLuottamuksellisiaTietoja) { raportit =>
          raportit shouldBe empty
        }
      }
    }

    "Käyttäjä oikeuksien tarkistus" - {
      "sallii koulutustoimijan oikeuksilla hakiessa koulutustoimijan alla olevien oppilaitosten raportit" in {
        verifyMahdollisetRaportit(helsinginKaupunki, user = helsinginKaupunkiPalvelukäyttäjä) { raportit => {
           raportit should contain theSameElementsAs(List(
             EsiopetuksenRaportti.toString,
             EsiopetuksenOppijaMäärienRaportti.toString,
             PerusopetuksenVuosiluokka.toString,
             PerusopetuksenOppijaMääräRaportti.toString,
             TuvaPerusopetuksenOppijaMääräRaportti.toString,
             PerusopetuksenLisäopetuksenOppijaMääräRaportti.toString,
             LukioDiaIbInternationalESHOpiskelijamaarat.toString,
             LukioKurssikertyma.toString,
             LuvaOpiskelijamaarat.toString,
             LukioOpintopistekertyma.toString,
             KotikuntalaskelmaRaportti.toString,
             KunnanOppijatRaportti.toString,
           ))
          }
        }
      }
    }
  }

  "Organisaatiohierarkia raporttityypeillä -API" - {
    "Juuriorganisaatiot pääkäyttäjälle" in {
      verifyOrganisaatiohierarkia(paakayttaja) { hierarkia => {
        hierarkia.length shouldEqual 27
      }}
    }

    "Juuriorganisaatiot testikäyttäjälle kalle" in {
      verifyOrganisaatiohierarkia(kalle) { hierarkia => {
        hierarkia.length shouldEqual 26
      }}
    }

    "Juuriorganisaatiot Helsingin palvelukäyttäjälle" in {
      verifyOrganisaatiohierarkia(helsinginKaupunkiPalvelukäyttäjä) { hierarkia => {
        hierarkia.length shouldEqual 2
      }}
    }
  }

  private val organisaatiotJaRaporttityypitUrl = "api/raportit/organisaatiot-ja-raporttityypit"

  private def verifyMahdollisetRaportit(organisaatio: String, user: UserWithPassword = defaultUser)(f: Seq[String] => Unit) =
    verifyArrayResponse("api/raportit/organisaatiot-ja-raporttityypit", user, { arr =>
      def kaikki(orgs: Seq[Map[String, Any]]): Seq[Map[String, Any]] =
        if (orgs.isEmpty) orgs else orgs ++ kaikki(orgs.flatMap(_.get("children")).flatMap(_.asInstanceOf[Seq[Map[String, Any]]]))
      f(kaikki(arr.map(_.asInstanceOf[Map[String, Any]]))
        .filter(_.get("oid").contains(organisaatio))
        .flatMap(_.get("raportit"))
        .flatMap(_.asInstanceOf[Seq[String]])
        .distinct
      )
    })

  private def verifyOrganisaatiohierarkia(user: UserWithPassword = defaultUser)(f: Seq[Any] => Unit) =
    verifyArrayResponse(organisaatiotJaRaporttityypitUrl, user, f)

  private def verifyArrayResponse(uri: String, user: UserWithPassword = defaultUser, f: Seq[Any] => Unit) = {
    authGet(uri, user) {
      verifyResponseStatusOk()
      val parsedJson = JsonMethods.parse(body)
      parsedJson shouldBe a[JArray]
      val response = parsedJson.asInstanceOf[JArray].values

      f(response)
    }
  }
}
