package fi.oph.koski.api.misc

import fi.oph.koski.{DirtiesFixtures, KoskiApplicationForTests, KoskiHttpSpec}
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat._
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.UserWithPassword
import fi.oph.koski.koskiuser.MockUsers.{omniaKatselija, omniaTallentaja}
import fi.oph.koski.log.{AccessLogTester, AuditLogTester}
import fi.oph.koski.schema.HenkilötiedotJaOid
import fi.oph.koski.ytr.{MockYtrClient, YtrSsnWithPreviousSsns}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class OppijaSearchSpec extends AnyFreeSpec with Matchers with SearchTestMethods with KoskiHttpSpec with OpiskeluoikeusTestMethodsAmmatillinen with DirtiesFixtures {
  "/api/henkilo/search" - {
    "Finds by name" in {
      resetFixtures()
      searchForNames("eero") should equal(List("Jouni Çelik-Eerola", "Eero Esimerkki", "Eéro Jorma-Petteri Markkanen-Fagerström"))
    }
    "Find only those from your organization" in {
      searchForNames("eero", omniaKatselija) should equal(List("Eéro Jorma-Petteri Markkanen-Fagerström"))
    }
    "Finds by hetu" in {
      searchForNames("010101-123N") should equal(List("Eero Esimerkki"))
    }
    "Finds ylioppilas with multiple hetus by all hetus from YTR" in {
      KoskiApplicationForTests.cacheManager.invalidateAllCaches()
      MockYtrClient.latestOppijaJsonByHetu = None

      val oppija = KoskiSpecificMockOppijat.ylioppilas
      oppija.vanhatHetut.length should be >(0)

      searchForNames(oppija.hetu.get)

      MockYtrClient.latestOppijaJsonByHetu should be(Some(YtrSsnWithPreviousSsns(oppija.hetu.get, oppija.vanhatHetut)))
    }
    "Finds only those that are in Koski" in {
      searchForNames(masterEiKoskessa.hetu.get) should equal(Nil)
      searchForNames(slaveMasterEiKoskessa.henkilö.hetu.get) should equal(Nil)
    }
    "Finds with master info" in {
      createOrUpdate(KoskiSpecificMockOppijat.slaveMasterEiKoskessa.henkilö, defaultOpiskeluoikeus)

      searchForNames(masterEiKoskessa.hetu.get) should equal(List("Master Master"))
      searchForNames(slaveMasterEiKoskessa.henkilö.hetu.get) should equal(List("Master Master"))

      searchForNames(masterEiKoskessa.oid) should equal(List("Master Master"))
      searchForNames(slaveMasterEiKoskessa.henkilö.oid) should equal(List("Master Master"))

      // Löytää kaikki Master-nimiset oppijat:
      searchForNames(masterEiKoskessa.kokonimi) should equal(List("Master Master", "Master of Puppets"))
      searchForNames(slaveMasterEiKoskessa.henkilö.nimitiedot.kokonimi) should equal(Nil)
    }
    "Audit logging" in {
      search("eero", defaultUser) {
        AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPPIJA_HAKU", "target" -> Map("hakuEhto" -> "EERO")))
      }
    }
    "When query is too short" - {
      "Returns HTTP 400" in {
        search("aa", user = defaultUser) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.queryParam.searchTermTooShort("Hakusanan pituus alle 3 merkkiä."))
        }
      }
    }
    "GET endpoints" - {
      "Finds by hetu, and does not include hetu in access log" in {
        AccessLogTester.clearMessages()
        authGet("api/henkilo/hetu/010101-123N") {
          verifyResponseStatusOk()
          body should include("Esimerkki")
          AccessLogTester.getLatestMatchingAccessLog("/koski/api/henkilo/hetu/") should include("/koski/api/henkilo/hetu/* HTTP")
        }
      }
      "Finds by name, and does not include name in access log" in {
        AccessLogTester.clearMessages()
        authGet("api/henkilo/search?query=eero") {
          verifyResponseStatusOk()
          body should include("Eerola")
          AccessLogTester.getLatestMatchingAccessLog("/koski/api/henkilo/search") should include("/koski/api/henkilo/search?query=* HTTP")
        }
      }
      "Does not return a person whose opiskeluoikeudet are not visible to the user" in {
        authGet(s"api/henkilo/hetu/${eero.hetu.get}", omniaTallentaja) {
          verifyResponseStatusOk()
          JsonSerializer.parse[List[HenkilötiedotJaOid]](body) should equal(Nil)
        }
      }
      "Does not allow access for user with read-only access" in {
        AccessLogTester.clearMessages()
        authGet("api/henkilo/hetu/010101-123N", omniaKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden.kiellettyKäyttöoikeus("Ei sallittu ilman muokkausoikeuksia"))
        }
      }
    }
    "POST hetu endpoint" - {
      "Allow access for users with write access" in {
        AccessLogTester.clearMessages()
        postHenkilöHetu("010101-123N") {
          verifyResponseStatusOk()
        }
      }

      "Returns a person who has an opiskeluoikeus visible to the user" in {
        henkilötHetulla(markkanen.hetu.get, omniaTallentaja).map(_.oid) should equal(List(markkanen.oid))
      }

      "Returns a person who only has an opiskeluoikeus in YTR, if the user has access to it" in {
        henkilötHetulla(ylioppilas.hetu.get).map(_.oid) should equal(List(ylioppilas.oid))
        henkilötHetulla(ylioppilas.hetu.get, omniaTallentaja) should equal(Nil)
      }

      "Does not return a person whose opiskeluoikeudet are not visible to the user" in {
        henkilötHetulla(eero.hetu.get, omniaTallentaja) should equal(Nil)
      }

      "Creates a person found only in YTR with the name from YTR, but does not return them to a user without YTR access" in {
        val hetu = "080845-471D"
        def nimiOppijanumerorekisterissä = KoskiApplicationForTests.opintopolkuHenkilöFacade.findOppijaByHetu(hetu).map(h => (h.sukunimi, h.etunimet))

        nimiOppijanumerorekisterissä should equal(None)
        henkilötHetulla(hetu, omniaTallentaja) should equal(Nil)
        nimiOppijanumerorekisterissä should equal(Some(("Eläkeläinen", "Erkki")))
      }

      "Does not return a person who has no opiskeluoikeus" in {
        henkilötHetulla(eiKoskessa.hetu.get) should equal(Nil)
      }

      "Does not allow access for user with read-only access" in {
        AccessLogTester.clearMessages()
        postHenkilöHetu("010101-123N", omniaKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden.kiellettyKäyttöoikeus("Ei sallittu ilman muokkausoikeuksia"))
        }
      }
    }
  }

  private def henkilötHetulla(hetu: String, user: UserWithPassword = defaultUser): List[HenkilötiedotJaOid] =
    postHenkilöHetu(hetu, user) {
      verifyResponseStatusOk()
      JsonSerializer.parse[List[HenkilötiedotJaOid]](body)
    }
}
