package fi.oph.koski.api.misc

import fi.oph.koski.KoskiHttpSpec
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.MockUsers
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema.{Koodistokoodiviite, OpiskeluoikeudenTyyppi}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class OppilaitosServletSpec extends AnyFreeSpec with Matchers with KoskiHttpSpec {
  "Mahdolliset opiskeluoikeuden tyypit organisaatiolle" - {
    "Palautetaan vain ne opiskeluoikeuden tyypit joihin annetulla käyttäjällä on oikeus" in {
      authGet(s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.kulosaarenAlaAste}", headers = authHeaders(MockUsers.esiopetusTallentaja)) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo) should equal(List(OpiskeluoikeudenTyyppi.esiopetus.koodiarvo))
      }
    }
    "Toisen organisaation katseluoikeus ei lisää tarjottavia tyyppejä" in {
      authGet(s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.kulosaarenAlaAste}", headers = authHeaders(MockUsers.helsinkiEsiopetusTallentajaJaNormaalikoulunKatselija)) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo) should equal(List(OpiskeluoikeudenTyyppi.esiopetus.koodiarvo))
      }
    }
    "Hankintakoulutuksessa koulutustoimijan oikeudet riittävät oman organisaation ulkopuoliselle oppilaitokselle" in {
      authGet(s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.varsinaisSuomenKansanopisto}", headers = authHeaders(MockUsers.helsinkiTallentaja)) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo) should contain(OpiskeluoikeudenTyyppi.taiteenperusopetus.koodiarvo)
      }
      authGet(s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.päiväkotiTouhula}", headers = authHeaders(MockUsers.esiopetusTallentaja)) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo) should equal(List(OpiskeluoikeudenTyyppi.esiopetus.koodiarvo))
      }
    }
    "Pohjoiskalotin koulutussäätiölle palautetaan vain muks ja ammatillinen" in {
      authGet(
        s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.PohjoiskalotinKoulutussäätiö.oppilaitos}",
        headers = authHeaders(MockUsers.pohjoiskalotinKoulutussäätiöKäyttäjä)
      ) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo).toSet should equal(
          Set(OpiskeluoikeudenTyyppi.muukuinsaanneltykoulutus.koodiarvo, OpiskeluoikeudenTyyppi.ammatillinenkoulutus.koodiarvo)
        )
      }
    }
    "Ahvenanmaalaiselle peruskoululle palautetaan Ahvenanmaan perusopetus manner-Suomen perusopetuksen tyyppien sijaan" in {
      authGet(
        s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.övernäsSkola}",
        headers = authHeaders(MockUsers.paakayttaja)
      ) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo).toSet should equal(
          Set(
            OpiskeluoikeudenTyyppi.ahvenanmaanperusopetus.koodiarvo,
            OpiskeluoikeudenTyyppi.esiopetus.koodiarvo,
            OpiskeluoikeudenTyyppi.perusopetukseenvalmistavaopetus.koodiarvo,
            OpiskeluoikeudenTyyppi.tuva.koodiarvo,
            OpiskeluoikeudenTyyppi.muukuinsaanneltykoulutus.koodiarvo,
            OpiskeluoikeudenTyyppi.taiteenperusopetus.koodiarvo
          )
        )
      }
    }
    "Manner-Suomen peruskoululle ei tarjota Ahvenanmaan perusopetusta" in {
      authGet(
        s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.kulosaarenAlaAste}",
        headers = authHeaders(MockUsers.paakayttaja)
      ) {
        verifyResponseStatusOk()
        val tyypit = JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo)
        tyypit should contain(OpiskeluoikeudenTyyppi.perusopetus.koodiarvo)
        tyypit should not contain OpiskeluoikeudenTyyppi.ahvenanmaanperusopetus.koodiarvo
      }
    }
    "Ahvenanmaalaiselle ammatilliselle oppilaitokselle palautetaan Ahvenanmaan ammatillinen koulutus manner-Suomen ammatillisen sijaan" in {
      authGet(
        s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.ålandsYrkesgymnasium}",
        headers = authHeaders(MockUsers.paakayttaja)
      ) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo).toSet should equal(
          Set(
            OpiskeluoikeudenTyyppi.ahvenanmaanperusopetus.koodiarvo,
            OpiskeluoikeudenTyyppi.ahvenanmaanammatillinenkoulutus.koodiarvo,
            OpiskeluoikeudenTyyppi.tuva.koodiarvo,
            OpiskeluoikeudenTyyppi.muukuinsaanneltykoulutus.koodiarvo,
            OpiskeluoikeudenTyyppi.taiteenperusopetus.koodiarvo
          )
        )
      }
    }
    "Manner-Suomen ammatilliselle oppilaitokselle ei tarjota Ahvenanmaan ammatillista koulutusta" in {
      authGet(
        s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.stadinAmmattiopisto}",
        headers = authHeaders(MockUsers.paakayttaja)
      ) {
        verifyResponseStatusOk()
        val tyypit = JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo)
        tyypit should contain(OpiskeluoikeudenTyyppi.ammatillinenkoulutus.koodiarvo)
        tyypit should not contain OpiskeluoikeudenTyyppi.ahvenanmaanammatillinenkoulutus.koodiarvo
      }
    }
    "Muks-organisaatiolle palautetaan vain muks ja TPO" in {
      authGet(
        s"api/oppilaitos/opiskeluoikeustyypit/${MockOrganisaatiot.MuuKuinSäänneltyKoulutusToimija.oppilaitos}",
        headers = authHeaders(MockUsers.muuKuinSäänneltyKoulutusYritys)
      ) {
        verifyResponseStatusOk()
        JsonSerializer.parse[List[Koodistokoodiviite]](body).map(_.koodiarvo).toSet should equal(
          Set(OpiskeluoikeudenTyyppi.muukuinsaanneltykoulutus.koodiarvo, OpiskeluoikeudenTyyppi.taiteenperusopetus.koodiarvo)
        )
      }
    }
  }
}
