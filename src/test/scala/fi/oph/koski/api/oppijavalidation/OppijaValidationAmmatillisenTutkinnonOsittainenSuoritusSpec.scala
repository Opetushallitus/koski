package fi.oph.koski.api.oppijavalidation

import fi.oph.koski.KoskiHttpSpec
import fi.oph.koski.api.misc.PutOpiskeluoikeusTestMethods
import fi.oph.koski.documentation.AmmatillinenExampleData._
import fi.oph.koski.documentation.ExampleData._
import fi.oph.koski.documentation.MuunAmmatillisenKoulutuksenExample.muuAmmatillinenKoulutusKokonaisuuksillaOpiskeluoikeus
import fi.oph.koski.documentation.{AmmatillinenExampleData, AmmattitutkintoExample}
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat.{amiksenKorottaja, tyhjä}
import fi.oph.koski.http.{ErrorMatcher, KoskiErrorCategory}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.MockUsers
import fi.oph.koski.koskiuser.MockUsers.{omniaTallentaja, stadinAmmattiopistoJaOppisopimuskeskusTallentaja}
import fi.oph.koski.localization.LocalizedStringImplicits._
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema.Organisaatio.Oid
import fi.oph.koski.schema.{YhteisenTutkinnonOsanOsaAlueenSuoritus, _}

import java.time.LocalDate
import java.time.LocalDate.{of => date}

class OppijaValidationAmmatillisenTutkinnonOsittainenSuoritusSpec extends TutkinnonPerusteetTest[AmmatillinenOpiskeluoikeus] with KoskiHttpSpec with PutOpiskeluoikeusTestMethods[AmmatillinenOpiskeluoikeus] {

  def tag = implicitly[reflect.runtime.universe.TypeTag[AmmatillinenOpiskeluoikeus]]
  override def defaultOpiskeluoikeus = makeOpiskeluoikeus(alkamispäivä = longTimeAgo)

  def makeOpiskeluoikeus(
    alkamispäivä: LocalDate = longTimeAgo,
    oppilaitos: Oppilaitos = Oppilaitos(MockOrganisaatiot.stadinAmmattiopisto),
    suoritus: AmmatillinenPäätasonSuoritus = osittainenSuoritusKesken,
    tila: Option[Koodistokoodiviite] = None
  ) = AmmatillinenOpiskeluoikeus(
    tila = AmmatillinenOpiskeluoikeudenTila(
      List(
        AmmatillinenOpiskeluoikeusjakso(alkamispäivä, opiskeluoikeusLäsnä, Some(valtionosuusRahoitteinen))
      ) ++ tila.map(t => AmmatillinenOpiskeluoikeusjakso(date(2023, 12, 31), t, Some(valtionosuusRahoitteinen))).toList
    ),
    oppilaitos = Some(oppilaitos),
    suoritukset = List(suoritus)
  )

  def valmisTutkinnonOsa = osittaisenTutkinnonOsaSuoritus
  def osittainenSuoritusKesken = ammatillisenTutkinnonOsittainenSuoritus.copy(vahvistus = None, keskiarvo = None)

  "Ammatillisen koulutuksen opiskeluoikeuden lisääminen" - {
    "Valideilla tiedoilla" - {
      "palautetaan HTTP 200" in {
        setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus) {
          verifyResponseStatusOk()
        }
      }
    }

    "Kun tutkintosuoritus puuttuu" - {
      "palautetaan HTTP 400 virhe"  in {
        setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus.copy(suoritukset = Nil)) (verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*lessThanMinimumNumberOfItems.*".r)))
      }
    }

    "Tutkinnon perusteet ja rakenne" - {
      "Tutkinnon osat ja arvionnit" - {
        val kestävälläTavallaToimiminen = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite("100431", "tutkinnonosat"), true, None)

        "Valtakunnallinen tutkinnonosa" - {
          "Tutkinnon osa ja arviointi ok" - {
            "palautetaan HTTP 200" in (setupOppijaWithTutkinnonOsaSuoritus(osittaisenTutkinnonOsaSuoritus) (verifyResponseStatusOk()))
          }

          "Ilman tutkinnon osan ryhmätietoa" - {
            "palautetaan HTTP 200" in (setupOppijaWithTutkinnonOsaSuoritus(osittaisenTutkinnonOsaSuoritus.copy(tutkinnonOsanRyhmä = None)) (verifyResponseStatusOk()))
          }

          "Syötetään keskiarvo ja tieto siitä, että keskiarvo sisältää mukautettuja arvosanoja" - {
            val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(keskiarvo = Some(3.0f), keskiarvoSisältääMukautettujaArvosanoja = Some(true))
            "palautetaan HTTP 200" in (setupOppijaWithTutkintoSuoritus(suoritus) (verifyResponseStatusOk()))
          }

          "Tutkinnon osa ei kuulu tutkintorakenteeseen" - {
            "palautetaan HTTP 200 (osittaisissa suorituksissa ei validoida rakennetta)" in (setupOppijaWithTutkinnonOsaSuoritus(osittaisenTutkinnonOsaSuoritus.copy(koulutusmoduuli = kestävälläTavallaToimiminen))(
              verifyResponseStatusOk()))
          }

          "Tutkinnon osaa ei ei löydy koodistosta" - {
            "palautetaan HTTP 400" in (setupOppijaWithTutkinnonOsaSuoritus(osittaisenTutkinnonOsaSuoritus.copy(
              koulutusmoduuli = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite("9923123", "tutkinnonosat"), true, None)))
              (verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, """.*"message":"Koodia tutkinnonosat/9923123 ei löydy koodistosta","errorType":"tuntematonKoodi".*""".r))))
          }
        }

        "Paikallinen tutkinnonosa" - {
          "Tutkinnon osa ja arviointi ok" - {
            val suoritus = paikallinenTutkinnonOsaSuoritus
            "palautetaan HTTP 200" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus) (verifyResponseStatusOk()))
          }

          "Laajuus negatiivinen" - {
            val suoritus = paikallinenTutkinnonOsaSuoritus.copy(koulutusmoduuli = paikallinenTutkinnonOsa.copy(laajuus = Some(laajuus.copy(arvo = -1))))
            "palautetaan HTTP 400" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus) (
              verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*exclusiveMinimumValue.*".r)))
            )
          }
        }

        "Tuntematon tutkinnonosa" - {
          "palautetaan HTTP 400 virhe"  in {
            val suoritus = paikallinenTutkinnonOsaSuoritus.copy(tyyppi = Koodistokoodiviite(koodiarvo = "tuntematon", koodistoUri = "suorituksentyyppi"))
            setupOppijaWithTutkinnonOsaSuoritus(suoritus) (
              verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*101053, 101054, 101055, 101056.*".r))
            )
          }
        }

        "Tutkinnon osa toisesta tutkinnosta" - {
          val autoalanTyönjohdonErikoisammattitutkinto = AmmatillinenTutkintoKoulutus(Koodistokoodiviite("457305", "koulutus"), Some("40/011/2001"))

          def osanSuoritusToisestaTutkinnosta(tutkinto: AmmatillinenTutkintoKoulutus, tutkinnonOsa: MuuKuinYhteinenTutkinnonOsa): OsittaisenAmmatillisenTutkinnonOsanSuoritus = osittaisenTutkinnonOsaSuoritus.copy(
            tutkinto = Some(tutkinto),
            koulutusmoduuli = tutkinnonOsa
          )

          "Kun tutkinto löytyy ja osa kuuluu sen rakenteeseen" - {
            val suoritus = osanSuoritusToisestaTutkinnosta(autoalanTyönjohdonErikoisammattitutkinto, kestävälläTavallaToimiminen)
            "palautetaan HTTP 200" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus)(
              verifyResponseStatusOk()))
          }

          "Tutkinnon perusteen nimi täydennetään ePerusteista diaarinumeron perusteella" in {
            val autoalanPerustutkinto2017 = AmmatillinenTutkintoKoulutus(Koodistokoodiviite("351301", "koulutus"), Some("OPH-2762-2017"))
            List(
              osittaisenTutkinnonOsaSuoritus.copy(tutkinto = Some(autoalanPerustutkinto2017)),
              yhteisenTutkinnonOsanSuoritus.copy(
                koulutusmoduuli = yhteisenTutkinnonOsanSuoritus.koulutusmoduuli.copy(laajuus = Some(LaajuusOsaamispisteissä(5))),
                tutkinto = Some(autoalanPerustutkinto2017)
              )
            ).foreach { suoritus =>
              setupOppijaWithTutkinnonOsaSuoritus(suoritus)(verifyResponseStatusOk())
              lastOpiskeluoikeusByHetu(defaultHenkilö).suoritukset.head.osasuoritusLista.head match {
                case os: MahdollisestiToiseenTutkintoonLiittyvä => os.tutkinto.flatMap(_.perusteenNimi).map(_.get("fi")) should equal(Some("Autoalan perustutkinto"))
                case os => fail(s"Odottamaton osasuoritus $os")
              }
            }
          }

          "Kun tutkintoa ei löydy" - {
            val suoritus = osanSuoritusToisestaTutkinnosta(AmmatillinenTutkintoKoulutus(Koodistokoodiviite("123456", "koulutus"), Some("40/011/2001")), kestävälläTavallaToimiminen)
            "palautetaan HTTP 400" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus)(
              verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, """.*"message":"Koodia koulutus/123456 ei löydy koodistosta","errorType":"tuntematonKoodi".*""".r))))
          }

          "Kun osa ei kuulu annetun tutkinnon rakenteeseen" - {
            val suoritus = osanSuoritusToisestaTutkinnosta(autoalanPerustutkinto, kestävälläTavallaToimiminen)
            "palautetaan HTTP 200 (ei validoida rakennetta tässä)" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus)(
              verifyResponseStatusOk()))
          }

          "Kun tutkinnolla ei ole diaarinumeroa" - {
            val suoritus = osanSuoritusToisestaTutkinnosta(autoalanTyönjohdonErikoisammattitutkinto.copy(perusteenDiaarinumero = None), kestävälläTavallaToimiminen)
            "palautetaan HTTP 400 (diaarinumero vaaditaan)" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus)(
              verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.rakenne.diaariPuuttuu("Annettiin koulutus ilman perusteen diaarinumeroa. Diaarinumero on pakollinen päätason suorituksilla."))))
          }

          "Kun tutkinnon diaarinumero on virheellinen" - {
            "palautetaan HTTP 400" in (setupOppijaWithTutkinnonOsaSuoritus(osanSuoritusToisestaTutkinnosta(
              autoalanTyönjohdonErikoisammattitutkinto.copy(perusteenDiaarinumero = Some("Boom boom kah")),
              kestävälläTavallaToimiminen))(
                verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.rakenne.tuntematonDiaari(s"Opiskeluoikeuden voimassaoloaikana voimassaolevaa tutkinnon perustetta ei löydy diaarinumerolla Boom boom kah"))))
          }

          "Kun tunnustettu osa ei kuulu annetun osittaisen tutkinnon rakenteeseen eikä sen peruste ole voimassa" - {
            val suoritus = osanSuoritusToisestaTutkinnosta(autoalanTyönjohdonErikoisammattitutkinto.copy(perusteenDiaarinumero = Some("1000/011/2014")), kestävälläTavallaToimiminen) match {
              case m: MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => m.copy(tunnustettu = Some(tunnustettu))
            }
            "palautetaan HTTP 200 (ei validoida rakennetta tässä)" in (setupOppijaWithTutkinnonOsaSuoritus(suoritus)(
              verifyResponseStatusOk()))
          }

          "Paikallinen tutkinnon osa toisesta tutkinnosta" - {
            val ajoneuvoalanAmmattitutkinto2025Koulutus = AmmatillinenTutkintoKoulutus(Koodistokoodiviite("354345", "koulutus"), Some("OPH-3418-2025"))
            def ammattitutkinto2025OsittainenSuoritus(osasuoritus: OsittaisenAmmatillisenTutkinnonOsanSuoritus) =
              osittainenSuoritusKesken.copy(
                koulutusmoduuli = ajoneuvoalanAmmattitutkinto2025Koulutus,
                suoritustapa = Koodistokoodiviite("reformi", "ammatillisentutkinnonsuoritustapa"),
                osaamisala = None,
                tutkintonimike = None,
                osasuoritukset = Some(List(osasuoritus))
              )

            "Kun päätason tutkinnon perusteen voimassaolo alkaa 1.8.2025 tai jälkeen, paikallista tutkinnon osaa toisesta tutkinnosta ei hyväksytä" - {
              val osa = paikallinenTutkinnonOsaSuoritus.copy(
                tutkinto = Some(autoalanPerustutkinto),
                tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
              )
              "palautetaan HTTP 400" in (setupOppijaWithTutkintoSuoritus(ammattitutkinto2025OsittainenSuoritus(osa))(
                verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.rakenne.paikallinenTutkinnonOsaToisestaTutkinnosta(
                  "Paikallista tutkinnon osaa 'paikallinen osa' ei voi merkitä tutkinnon osaksi toisesta tutkinnosta."
                ))))
            }

            "Kun päätason tutkinnon perusteen voimassaolo alkaa ennen 1.8.2025, paikallinen tutkinnon osa toisesta tutkinnosta hyväksytään" - {
              val osa = paikallinenTutkinnonOsaSuoritus.copy(
                tutkinto = Some(ajoneuvoalanAmmattitutkinto2025Koulutus),
                tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
              )
              "palautetaan HTTP 200" in (setupOppijaWithTutkinnonOsaSuoritus(osa)(
                verifyResponseStatusOk()))
            }
          }

          "Toisesta tutkinnosta -perusteen voimassaolo arviointipäivänä" - {
            val ajoneuvoalanAmmattitutkinto2025Koulutus = AmmatillinenTutkintoKoulutus(Koodistokoodiviite("354345", "koulutus"), Some("OPH-3418-2025"))
            def ammattitutkinto2025OsittainenSuoritus(osasuoritus: OsittaisenAmmatillisenTutkinnonOsanSuoritus) =
              osittainenSuoritusKesken.copy(
                koulutusmoduuli = ajoneuvoalanAmmattitutkinto2025Koulutus,
                suoritustapa = Koodistokoodiviite("reformi", "ammatillisentutkinnonsuoritustapa"),
                osaamisala = None,
                tutkintonimike = None,
                osasuoritukset = Some(List(osasuoritus))
              )

            "Kun arviointipäivä on ennen toisesta-perusteen voimassaolon alkua, palautetaan HTTP 400" - {
              val osa = osittaisenTutkinnonOsaSuoritus.copy(
                tutkinto = Some(autoalanPerustutkinto),
                koulutusmoduuli = kestävälläTavallaToimiminen,
                arviointi = arviointiHyvä(date(2015, 7, 31)),
                tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
              )
              "palautetaan HTTP 400" in (setupOppijaWithTutkintoSuoritus(ammattitutkinto2025OsittainenSuoritus(osa))(
                verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.rakenne.perusteEiVoimassa(
                  "Tutkinnon osan 'Kestävällä tavalla toimiminen' perusteen 39/011/2014 tulee olla voimassa tai siirtymäajalla arviointipäivänä 2015-07-31."
                ))))
            }

            "Kun arviointipäivä on toisesta-perusteen voimassaolon alkamisen jälkeen, palautetaan HTTP 200" - {
              val osa = osittaisenTutkinnonOsaSuoritus.copy(
                tutkinto = Some(autoalanPerustutkinto),
                koulutusmoduuli = kestävälläTavallaToimiminen,
                arviointi = arviointiHyvä(date(2015, 8, 1)),
                tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
              )
              "palautetaan HTTP 200" in (setupOppijaWithTutkintoSuoritus(ammattitutkinto2025OsittainenSuoritus(osa))(
                verifyResponseStatusOk()))
            }
          }
        }

        "Suorituksen tila" - {
          def copySuoritus(a: Option[List[AmmatillinenArviointi]], v: Option[HenkilövahvistusValinnaisellaTittelillä], ap: Option[LocalDate] = None): OsittaisenAmmatillisenTutkinnonOsanSuoritus = {
            val alkamispäivä = ap.orElse(osittaisenTutkinnonOsaSuoritus.alkamispäivä)
            osittaisenTutkinnonOsaSuoritus.copy(arviointi = a, vahvistus = v, alkamispäivä = alkamispäivä)
          }

          def put(suoritus: OsittaisenAmmatillisenTutkinnonOsanSuoritus)(f: => Unit) = {
            setupOppijaWithTutkinnonOsaSuoritus(suoritus)(f)
          }


          "Arviointi puuttuu" - {
            "palautetaan HTTP 200" in (put(copySuoritus(None, None)) (
              verifyResponseStatusOk()
            ))
          }

          "Suorituksella arviointi ja vahvistus" - {
            "palautetaan HTTP 200" in (put(copySuoritus(arviointiHyvä(), vahvistusValinnaisellaTittelillä(LocalDate.parse("2016-08-08")))) (
              verifyResponseStatusOk()
            ))
          }

          "Vahvistus annettu, mutta arviointi puuttuu" - {
            "palautetaan HTTP 400" in (put(copySuoritus(None, vahvistusValinnaisellaTittelillä(LocalDate.parse("2016-08-08")))) (
              verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.tila.vahvistusIlmanArviointia("Suorituksella tutkinnonosat/100432 on vahvistus, vaikka arviointi puuttuu"))
            ))
          }

          "Vahvistuksen myöntäjähenkilö puuttuu" - {
            "palautetaan HTTP 400" in (put(copySuoritus(arviointiHyvä(), Some(HenkilövahvistusValinnaisellaTittelilläJaValinnaisellaPaikkakunnalla(LocalDate.parse("2016-08-08"), Some(helsinki), stadinOpisto, Nil)))) (
              verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*lessThanMinimumNumberOfItems.*".r))
            ))
          }

          "Arviointi" - {
            "Arviointiasteikko on tuntematon" - {
              "palautetaan HTTP 400" in (put(copySuoritus(Some(List(AmmatillinenArviointi(Koodistokoodiviite("2", "vääräasteikko"), date(2015, 5, 1)))), None))
                (verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*arviointiasteikkoammatillinenhyvaksyttyhylatty.*enumValueMismatch.*".r))))
            }

            "Arvosana ei kuulu perusteiden mukaiseen arviointiasteikkoon" - {
              "palautetaan HTTP 400" in (put(copySuoritus(Some(List(AmmatillinenArviointi(Koodistokoodiviite("x", "arviointiasteikkoammatillinent1k3"), date(2015, 5, 1)))), None))
                (verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, """.*"message":"Koodia arviointiasteikkoammatillinent1k3/x ei löydy koodistosta","errorType":"tuntematonKoodi".*""".r))))
            }
          }

          "Suorituksen päivämäärät" - {
            def päivämäärillä(alkamispäivä: String, arviointipäivä: String, vahvistuspäivä: String) = {
              copySuoritus(arviointiHyvä(LocalDate.parse(arviointipäivä)), vahvistusValinnaisellaTittelillä(LocalDate.parse(vahvistuspäivä)), Some(LocalDate.parse(alkamispäivä)))
            }

            "Päivämäärät kunnossa" - {
              "palautetaan HTTP 200"  in (put(päivämäärillä("2015-08-01", "2016-05-30", "2016-06-01"))(
                verifyResponseStatusOk()))
            }

            "Päivämäärät tulevaisuudessa" - {
              "palautetaan HTTP 200"  in (put(päivämäärillä("2115-08-01", "2116-05-30", "2116-06-01"))(
                verifyResponseStatusOk()))
            }

            "alkamispäivä > arviointi.päivä" - {
              "palautetaan HTTP 400"  in (put(päivämäärillä("2016-08-01", "2015-05-31", "2015-05-31"))(
                verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.date.arviointiEnnenAlkamispäivää("suoritus.alkamispäivä (2016-08-01) oltava sama tai aiempi kuin suoritus.arviointi.päivä (2015-05-31)"))))
            }

            "arviointi.päivä > vahvistus.päivä" - {
              "palautetaan HTTP 400"  in (put(päivämäärillä("2015-08-01", "2016-05-31", "2016-05-30"))(
                verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.date.vahvistusEnnenArviointia("suoritus.arviointi.päivä (2016-05-31) oltava sama tai aiempi kuin suoritus.vahvistus.päivä (2016-05-30)"))))
            }
          }

          "Kun tutkinto on vahvistettu" - {
            def osasuorituksilla(osasuoritukset: List[OsittaisenAmmatillisenTutkinnonOsanSuoritus], opiskeluoikeus: AmmatillinenOpiskeluoikeus) = {
              opiskeluoikeus.copy(suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(
                osasuoritukset = ammatillisenTutkinnonOsittainenSuoritus.osasuoritukset.map(_ ::: osasuoritukset)
              )))
            }
            val opiskeluoikeusVahvistetullaSuorituksella = defaultOpiskeluoikeus.copy(
              suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus))

            "Ammatillisen tutkinnon osan suoritus puuttuu" - {
              val opiskeluoikeus = opiskeluoikeusVahvistetullaSuorituksella.copy(suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(
                  osasuoritukset = ammatillisenTutkinnonOsittainenSuoritus.osasuoritukset.map(_.filterNot(_.isInstanceOf[MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus]))
                )))
              "Palautetaan HTTP 400" in (setupOppijaWithOpiskeluoikeus(opiskeluoikeus) (
                verifyResponseStatus(400,
                  KoskiErrorCategory.badRequest.validation.tila.valmiiksiMerkityltäPuuttuuOsasuorituksia("Suoritus koulutus/361902 on merkitty valmiiksi, mutta sillä ei ole ammatillisen tutkinnon osan suoritusta tai opiskeluoikeudelta puuttuu linkitys"),
                  KoskiErrorCategory.badRequest.validation.ammatillinen.osatutkintotavoitteisenValmistuminen()
                )))
            }

            "Ammatillisen tutkinnon osan suoritus puuttuu, linkitys tehty" - {
              "Samaan oppilaitokseen, palautetaan HTTP 200" in {
                val stadinOpiskeluoikeus: AmmatillinenOpiskeluoikeus = createOpiskeluoikeus(defaultHenkilö, defaultOpiskeluoikeus, user = stadinAmmattiopistoJaOppisopimuskeskusTallentaja, resetFixtures = true)
                val kuoriOpiskeluoikeus = createLinkitetytOpiskeluoikeudet(stadinOpiskeluoikeus, MockOrganisaatiot.omnia).copy(
                  suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(
                    osasuoritukset = ammatillisenTutkinnonOsittainenSuoritus.osasuoritukset.map(_.filterNot(_.isInstanceOf[MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus]))
                  ))
                )

                putOpiskeluoikeus(kuoriOpiskeluoikeus)(verifyResponseStatusOk())
              }

              "Samaan oppilaitokseen valmis kuoriopiskeluoikeus ilman keskiarvoa, palautetaan HTTP 200" in {
                val stadinOpiskeluoikeus: AmmatillinenOpiskeluoikeus = createOpiskeluoikeus(defaultHenkilö, defaultOpiskeluoikeus, user = stadinAmmattiopistoJaOppisopimuskeskusTallentaja, resetFixtures = true)
                val kuoriOpiskeluoikeus = createLinkitetytOpiskeluoikeudet(stadinOpiskeluoikeus, MockOrganisaatiot.omnia).copy(
                  suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(
                    keskiarvo = None,
                    vahvistus = vahvistus(LocalDate.of(2020,1, 1)),
                    osasuoritukset = ammatillisenTutkinnonOsittainenSuoritus.osasuoritukset.map(_.filterNot(_.isInstanceOf[MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus]))
                  ))
                )

                putOpiskeluoikeus(kuoriOpiskeluoikeus)(verifyResponseStatusOk())
              }

              "Eri oppilaitokseen, palautetaan HTTP 200" in {
                val stadinOpiskeluoikeus: AmmatillinenOpiskeluoikeus = createOpiskeluoikeus(defaultHenkilö, defaultOpiskeluoikeus, user = stadinAmmattiopistoJaOppisopimuskeskusTallentaja, resetFixtures = true)
                val kuoriOpiskeluoikeus = createLinkitetytOpiskeluoikeudet(stadinOpiskeluoikeus, MockOrganisaatiot.omnia).copy(
                  suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(
                    toimipiste = OidOrganisaatio(MockOrganisaatiot.jyväskylänNormaalikoulu),
                    osasuoritukset = ammatillisenTutkinnonOsittainenSuoritus.osasuoritukset.map(_.filterNot(_.isInstanceOf[MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus]))
                  ))
                )

                putOpiskeluoikeus(kuoriOpiskeluoikeus)(verifyResponseStatusOk())
              }
            }

            "Vahvistamaton yhteisen ammatillisen tutkinnon osa" - {
              val vahvistamatonYhteisenTutkinnonOsanSuoritus = yhteisenTutkinnonOsanSuoritus.copy(vahvistus = None, arviointi = None)

              "Vahvistetuilla osan osa-alueille" - {
                "Palautetaan HTTP 200" in (setupOppijaWithOpiskeluoikeus(osasuorituksilla(List(vahvistamatonYhteisenTutkinnonOsanSuoritus), opiskeluoikeusVahvistetullaSuorituksella))) (
                  verifyResponseStatusOk())
              }

              "Yksi keskeneräinen osan osa-alue" - {
                val yhtäOsasuorituksiaEiVahvistettu = vahvistamatonYhteisenTutkinnonOsanSuoritus.copy(
                  osasuoritukset = Some(vahvistamatonYhteisenTutkinnonOsanSuoritus.osasuoritukset.toList.flatten :+ YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))), arviointi = None))
                )
                "Palautetaan HTTP 400" in (setupOppijaWithOpiskeluoikeus(osasuorituksilla(List(yhtäOsasuorituksiaEiVahvistettu), opiskeluoikeusVahvistetullaSuorituksella))) (
                  verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.tila.keskeneräinenOsasuoritus("Valmiiksi merkityllä suorituksella koulutus/361902 on keskeneräinen osasuoritus tutkinnonosat/101054")))
              }

              "Ilman osan osa-alueita" - {
                val eiOsaAlueita = vahvistamatonYhteisenTutkinnonOsanSuoritus.copy(osasuoritukset = None)
                "Palautetaan HTTP 400" in (setupOppijaWithOpiskeluoikeus(osasuorituksilla(List(eiOsaAlueita), opiskeluoikeusVahvistetullaSuorituksella))) (
                  verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.tila.keskeneräinenOsasuoritus("Valmiiksi merkityllä suorituksella koulutus/361902 on keskeneräinen osasuoritus tutkinnonosat/101054")))
              }
            }

            "Tutkinnon osa, jolta puuttuu arviointi" - {
              val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(autoalanPerustutkinnonSuoritus().copy(
                suoritustapa = tutkinnonSuoritustapaNäyttönä,
                vahvistus = vahvistus(LocalDate.parse("2016-10-08")),
                osasuoritukset = Some(List(tutkinnonOsanSuoritusAutoala.copy(arviointi = None)))
              )))

              "palautetaan HTTP 400" in (setupOppijaWithOpiskeluoikeus(opiskeluoikeus) (
                verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.tila.keskeneräinenOsasuoritus("Valmiiksi merkityllä suorituksella koulutus/351301 on keskeneräinen osasuoritus tutkinnonosat/100023"))))
            }
          }
        }
      }
    }

    "Tutkinnon tila ja arviointi" - {
      def copySuoritus(ap: Option[LocalDate] = None, vahvistus: Option[HenkilövahvistusValinnaisellaPaikkakunnalla] = None, keskiarvo: Option[Double] = None) = {
        val alkamispäivä = ap.orElse(osittaisenTutkinnonOsaSuoritus.alkamispäivä)
        osittainenSuoritusKesken.copy(alkamispäivä = alkamispäivä, vahvistus = vahvistus, keskiarvo = keskiarvo)
      }

      def setupOppijWith(s: AmmatillisenTutkinnonOsittainenSuoritus)(f: => Unit) = {
        setupOppijaWithOpiskeluoikeus(defaultOpiskeluoikeus.copy(suoritukset = List(s)))(f)
      }

      "Kun vahvistus puuttuu" - {
        "palautetaan HTTP 200" in (setupOppijWith(copySuoritus()) (
          verifyResponseStatusOk()
        ))
      }

      "Kun vahvistus on annettu" - {
        "palautetaan HTTP 200" in (setupOppijWith(copySuoritus(vahvistus = vahvistus(LocalDate.now), keskiarvo = Some(4.0))) (
          verifyResponseStatusOk()
        ))
      }

      "Suorituksen päivämäärät" - {
        def päivämäärillä(alkamispäivä: String, vahvistuspäivä: String) = {
          copySuoritus(ap = Some(LocalDate.parse(alkamispäivä)), vahvistus = vahvistus(LocalDate.parse(vahvistuspäivä)), keskiarvo = Some(4.0))
        }

        "Päivämäärät kunnossa" - {
          "palautetaan HTTP 200"  in (setupOppijWith(päivämäärillä("2015-08-01", "2016-06-01"))(
            verifyResponseStatusOk()))
        }
      }
    }

    "Korotettuna suorituksena" - {

      def setupAndGetAlkuperäinen: AmmatillinenOpiskeluoikeus = {
        setupOppijaWithAndGetOpiskeluoikeus(AmmatillinenExampleData.perustutkintoOpiskeluoikeusValmis(), amiksenKorottaja)
      }

      def setupAndGetAlkuperäinenEiValidoida: AmmatillinenOpiskeluoikeus = {
        val oo = AmmatillinenExampleData.perustutkintoOpiskeluoikeusValmis()
        setupOppijaWithAndGetOpiskeluoikeus(oo.copy(
          suoritukset = List(oo.suoritukset.head.asInstanceOf[AmmatillisenTutkinnonSuoritus].copy(
            koulutusmoduuli = AmmatillinenTutkintoKoulutus(
              Koodistokoodiviite("361902", Some("Luonto- ja ympäristöalan perustutkinto"), "koulutus", None),
              Some("6/011/2015") // rakennevalidaatiota ohittava diaarinumero
            ),
          ))
        ), amiksenKorottaja)
      }

      val alkamispäivä = LocalDate.of(2023, 7, 1)
      val alkamispäiväLiianAikaisin = LocalDate.of(2023, 6, 30)

      val korotettuTutkinnonOsanSuoritus = osittaisenTutkinnonTutkinnonOsanSuoritus(k3, ammatillisetTutkinnonOsat, "100432", "Ympäristön hoitaminen", 35).copy(
        korotettu = Some(korotettu)
      )

      val korotettuYhteisenOsanOsaAlueenSuoritus = YhteisenTutkinnonOsanOsaAlueenSuoritus(
        koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
          PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))
        ),
        arviointi = Some(List(arviointiKiitettävä)),
        korotettu = Some(korotettu)
      )

      val defaultOsanOsaAlueenSuoritukset = List(
        YhteisenTutkinnonOsanOsaAlueenSuoritus(
          koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("MA", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
          arviointi = Some(List(arviointiKiitettävä)),
          tunnustettu = Some(tunnustettu)
        ),
        YhteisenTutkinnonOsanOsaAlueenSuoritus(
          koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
          arviointi = Some(List(arviointiKiitettävä)),
          tunnustettu = Some(tunnustettu)
        ),
        YhteisenTutkinnonOsanOsaAlueenSuoritus(
          koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
          arviointi = Some(List(arviointiKiitettävä)),
          tunnustettu = Some(tunnustettu)
        ),
        YhteisenTutkinnonOsanOsaAlueenSuoritus(
          koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("TVT", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(1))),
          arviointi = Some(List(arviointiKiitettävä.copy(päivä = date(2015, 1, 1)))),
          alkamispäivä = Some(date(2014, 1, 1)),
          tunnustettu = Some(tunnustettu),
          lisätiedot = Some(List(lisätietoOsaamistavoitteet))
        )
      )

      val korotettuYhteisenTutkinnonOsanSuoritus = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 12).copy(
        osasuoritukset = Some(List(
          korotettuYhteisenOsanOsaAlueenSuoritus,
        ) ++ defaultOsanOsaAlueenSuoritukset)
      )

      "Keskeneräinen korotus" - {
        "Korotuksen tiedot voi lisätä uudelle osittaiselle suoritukselle" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Korotuksen opiskeluoikeus ei voi alkaa aiemmin kuin 1.7.2023" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäiväLiianAikaisin)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.date.alkamispäivä("Ammatillisen korotuksen suorituksen opiskeluoikeus voi alkaa aikaisintaan 1.7.2023"))
          }
        }

        "Korotuksen opiskeluoikeudella voi olla vain yksi päätason suoritus" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuKeskiarvo = None,
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = None,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            )),
          )
          val näyttö = AmmattitutkintoExample.näyttötutkintoonValmistavanKoulutuksenSuoritus.copy(alkamispäivä = Some(alkamispäivä), vahvistus = vahvistus(alkamispäivä))
          val korotettuOo = AmmatillinenOpiskeluoikeus(
            tila = AmmatillinenOpiskeluoikeudenTila(List(
              AmmatillinenOpiskeluoikeusjakso(alkamispäivä, opiskeluoikeusLäsnä, Some(valtionosuusRahoitteinen))
            )),
            oppilaitos = Some(Oppilaitos(MockOrganisaatiot.stadinAmmattiopisto)),
            suoritukset = List(korotettuSuoritus, näyttö)
          )

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.useampiPäätasonSuoritus())
          }
        }

        "Korotuksen tietoja ei voi lisätä tutkinnon osan suoritukselle joka ei ole korotus" in {
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = None,
            korotettuKeskiarvo = None,
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = None,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.eiKorotuksenSuoritus())
          }
        }

        "Korotuksen tietoja ei voi lisätä tutkinnon suoritukselle" in {
          val korotettuSuoritus = ympäristöalanPerustutkintoValmis().copy(
            osasuoritukset = Some(List(
              AmmatillinenExampleData.yhteisenTutkinnonOsanSuoritus("101053", "Viestintä- ja vuorovaikutusosaaminen", k3, 11).copy(
                osasuoritukset = Some(List(
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = AmmatillisenTutkinnonÄidinkieli(Koodistokoodiviite("AI", "ammatillisenoppiaineet"), pakollinen = true, kieli = Koodistokoodiviite("AI1", "oppiaineaidinkielijakirjallisuus"), laajuus = Some(LaajuusOsaamispisteissä(5))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    korotettu = Some(korotettu)
                  )
                ))
              )
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.jsonSchema, ".*korotettu.*".r))
          }
        }

        "Korotettu keskiarvo saa puuttua keskeneräiseltä korotuksen suoritukselta" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = None,
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = None,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Korotettua keskiarvoa ei voi siirtää jos korotettua suoritusta ei ole linkitetty alkuperäiseen opiskeluoikeuteen" in {
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo())
          }
        }

        "Korotetun keskiarvon voi siirtää keskeneräiselle opiskeluoikeudelle vaikka kaikki korotukset ovat false" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus.copy(korotettu = Some(korotuksenYritys)),
              korotettuYhteisenTutkinnonOsanSuoritus.copy(
                osasuoritukset = Some(List(

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
                      PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))
                    ),
                    arviointi = Some(List(arviointiKiitettävä)),
                    korotettu = Some(korotettu)
                  ),

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("MA", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = Some(tunnustettu),
                    korotettu = None,
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = Some(tunnustettu),
                    korotettu = Some(korotettu)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = Some(tunnustettu),
                    korotettu = Some(korotettu)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("TVT", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(1))),
                    arviointi = Some(List(arviointiKiitettävä.copy(päivä = date(2015, 1, 1)))),
                    alkamispäivä = Some(date(2014, 1, 1)),
                    tunnustettu = Some(tunnustettu),
                    lisätiedot = Some(List(lisätietoOsaamistavoitteet)),
                    korotettu = Some(korotettu)
                  )
                ))
              )
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Korotettu-tietoja ei voi siirtää jos korotettua suoritusta ei ole linkitetty alkuperäiseen opiskeluoikeuteen" in {
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuOpiskeluoikeusOid = None,
            vahvistus = None,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.eiKorotuksenSuoritus())
          }
        }

        "Korotuksen suoritukselle ei voi siirtää osasuorituksia joita ei ole korotettu tai tunnustettu" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus.copy(
                osasuoritukset = Some(List(

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
                      PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))
                    ),
                    arviointi = Some(List(arviointiKiitettävä)),
                    korotettu = Some(korotettu)
                  ),

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("MA", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = None,
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = Some(korotettu)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = Some(korotettu)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("TVT", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(1))),
                    arviointi = Some(List(arviointiKiitettävä.copy(päivä = date(2015, 1, 1)))),
                    alkamispäivä = Some(date(2014, 1, 1)),
                    tunnustettu = None,
                    lisätiedot = Some(List(lisätietoOsaamistavoitteet)),
                    korotettu = Some(korotettu)
                  )
                ))
              )
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus())
          }
        }

        "Keskeneräisellä korotuksen opiskeluoikeudella ei tarvitse olla osasuorituksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            vahvistus = None,
            osasuoritukset = None
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Korotuksen suoritukselle ei voi siirtää tunnustettuja muun tutkinnon osan tai yhteisen tutkinnon osan suorituksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritusTunnustetullaMuunTutkinnonOsalla = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus.copy(tunnustettu = Some(tunnustettu))
            ))
          )

          putOpiskeluoikeus(makeOpiskeluoikeus(suoritus = korotettuSuoritusTunnustetullaMuunTutkinnonOsalla, alkamispäivä = alkamispäivä), amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus("Muun tutkinnon osan tai yhteisen tutkinnon osan suoritus ei voi olla tunnustettu korotuksen opiskeluoikeudella"))
          }

          val korotettuSuoritusTunnustetullaYhteisenTutkinnonOsalla = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuYhteisenTutkinnonOsanSuoritus.copy(
                tunnustettu = Some(tunnustettu)
              )
            ))
          )

          putOpiskeluoikeus(makeOpiskeluoikeus(suoritus = korotettuSuoritusTunnustetullaYhteisenTutkinnonOsalla, alkamispäivä = alkamispäivä), amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus("Muun tutkinnon osan tai yhteisen tutkinnon osan suoritus ei voi olla tunnustettu korotuksen opiskeluoikeudella"))
          }
        }
      }

      "Valmistunut korotus" - {
        "Valmistuneen korotuksen suorituksen voi siirtää" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus.copy(korotettu = Some(korotuksenYritys)),
              korotettuYhteisenTutkinnonOsanSuoritus
            )))

          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusValmistunut), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Jos korotuksen opiskeluoikeus on valmistunut, korotettu keskiarvo täytyy olla olemassa kun on onnistuneita korotuksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusValmistunut), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo("Valmistuneella korotuksen suorituksella on oltava korotettu keskiarvo, kun sillä on onnistuneita korotuksia"))
          }
        }

        "Korotettua keskiarvoa ei voi siirtää valmistuneelle opiskeluoikeudelle jos kaikki korotukset ovat jääneet yrityksiksi" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus.copy(korotettu = Some(korotuksenYritys)),
              korotettuYhteisenTutkinnonOsanSuoritus.copy(
                osasuoritukset = Some(List(

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
                      PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))
                    ),
                    arviointi = Some(List(arviointiKiitettävä)),
                    korotettu = Some(korotuksenYritys)
                  ),

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("MA", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = Some(OsaamisenTunnustaminen(None, Finnish("Tunnustettu"))),
                    korotettu = None,
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = Some(korotuksenYritys)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = Some(korotuksenYritys)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("TVT", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(1))),
                    arviointi = Some(List(arviointiKiitettävä.copy(päivä = date(2015, 1, 1)))),
                    alkamispäivä = Some(date(2014, 1, 1)),
                    tunnustettu = None,
                    lisätiedot = Some(List(lisätietoOsaamistavoitteet)),
                    korotettu = Some(korotuksenYritys)
                  )
                ))
              )
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusValmistunut), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo("Korotettua keskiarvoa ei voi siirtää jos kaikki korotuksen yritykset epäonnistuivat"))
          }
        }

        "Valmistuneen korotuksen opiskeluoikeuden voi siirtää, jos kaikki korotukset ovat jääneet yrityksiksi, eikä korotettua keskiarvoa ole annettu" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = None,
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = None,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus.copy(korotettu = Some(korotuksenYritys)),
              korotettuYhteisenTutkinnonOsanSuoritus.copy(
                osasuoritukset = Some(List(

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
                      PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))
                    ),
                    arviointi = Some(List(arviointiKiitettävä)),
                    korotettu = Some(korotuksenYritys)
                  ),

                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("MA", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = Some(OsaamisenTunnustaminen(None, Finnish("Tunnustettu"))),
                    korotettu = None,
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = Some(korotuksenYritys)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                    arviointi = Some(List(arviointiKiitettävä)),
                    tunnustettu = None,
                    korotettu = Some(korotuksenYritys)
                  ),
                  YhteisenTutkinnonOsanOsaAlueenSuoritus(
                    koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("TVT", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(1))),
                    arviointi = Some(List(arviointiKiitettävä.copy(päivä = date(2015, 1, 1)))),
                    alkamispäivä = Some(date(2014, 1, 1)),
                    tunnustettu = None,
                    lisätiedot = Some(List(lisätietoOsaamistavoitteet)),
                    korotettu = Some(korotuksenYritys)
                  )
                ))
              )
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusValmistunut), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Valmistuneella korotuksen opiskeluoikeudella tarvitsee olla osasuorituksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = None
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusValmistunut), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(
              400,
              KoskiErrorCategory.badRequest.validation.tila.valmiiksiMerkityltäPuuttuuOsasuorituksia("Suoritus koulutus/361902 on merkitty valmiiksi, mutta sillä ei ole ammatillisen tutkinnon osan suoritusta tai opiskeluoikeudelta puuttuu linkitys"),
              KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus(),
              KoskiErrorCategory.badRequest.validation.ammatillinen.osatutkintotavoitteisenValmistuminen()
            )
          }
        }

        "Korotuksen voi tehdä toisessa oppilaitoksessa" in {
          val omnia = Oppilaitos(oid = MockOrganisaatiot.omnia)
          val omniaHeaders = authHeaders(MockUsers.omniaTallentaja) ++ jsonContent

          val alkuperäinen = setupAndGetAlkuperäinen
          alkuperäinen.oppilaitos.get.oid should not equal omnia.oid

          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            toimipiste = omnia,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus.copy(korotettu = Some(korotuksenYritys)),
              korotettuYhteisenTutkinnonOsanSuoritus
            )))

          val korotettuOo = makeOpiskeluoikeus(
            oppilaitos = omnia,
            suoritus = korotettuSuoritus,
            tila = Some(opiskeluoikeusValmistunut),
            alkamispäivä = alkamispäivä,
          )

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja, omniaHeaders) {
            verifyResponseStatusOk()
          }
        }
      }

      "Katsotaan eronneeksi korotus" - {
        "Katsotaan eronneeksi -tilaisen voi tallentaa ilman osasuorituksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = None,
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = None,
            osasuoritukset = None,
            vahvistus = None
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusKatsotaanEronneeksi), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Katsotaan eronneeksi -tilaiselle ei voi tallentaa korotettua keskiarvoa" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = None,
            vahvistus = None
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusKatsotaanEronneeksi), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo("Jos korotuksen opiskeluoikeus on katsotaan eronneeksi -tilassa, ei suoritukselle voi siirtää korotettua keskiarvoa"))
          }
        }

        "Katsotaan eronneeksi -tilaiselle korotukselle ei voi siirtää osasuorituksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            keskiarvoSisältääMukautettujaArvosanoja = None,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = None,
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = None,
            vahvistus = None,
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, tila = Some(opiskeluoikeusKatsotaanEronneeksi), alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus("Jos korotuksen suoritus on katsotaan eronneeksi -tilassa, ei suoritukselle voi siirtää osasuorituksia"))
          }
        }
      }

      "Korotetun opiskeluoikeuden linkitys" - {
        "Linkityksen voi lisätä olemassaolevalle opiskeluoikeudelle jota ei ole aiemmin linkitetty" in {
          resetFixtures()

          val alkuperäinen = setupAndGetAlkuperäinen

          val korottamatonSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            osasuoritukset = None,
            vahvistus = None
          )
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            osasuoritukset = None,
            vahvistus = None
          )

          val korottamatonOo = putAndGetOpiskeluoikeus(makeOpiskeluoikeus(suoritus = korottamatonSuoritus, alkamispäivä = alkamispäivä), amiksenKorottaja)

          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä).copy(oid = korottamatonOo.oid)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatusOk()
          }
        }

        "Linkitystä ei voi poistaa tai muuttaa olemassaolevalta korotuksen opiskeluoikeudelta" in {
          resetFixtures()

          val alkup = setupAndGetAlkuperäinen

          putOpiskeluoikeus(makeOpiskeluoikeus(oppilaitos = Oppilaitos(MockOrganisaatiot.omnia), suoritus = ympäristöalanPerustutkintoValmis(), tila = Some(opiskeluoikeusValmistunut)), amiksenKorottaja)(
            verifyResponseStatusOk()
          )
          val alkup2 = lastOpiskeluoikeusByHetu(amiksenKorottaja)
          alkup.oid should not be alkup2.oid

          val korottamatonSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            osasuoritukset = None,
            vahvistus = None
          )
          def korotettuSuoritus(oid: Option[String]) = ammatillisenTutkinnonOsittainenSuoritus.copy(
            keskiarvo = None,
            korotettuOpiskeluoikeusOid = oid,
            osasuoritukset = None,
            vahvistus = None
          )
          val korotettuOo = putAndGetOpiskeluoikeus(makeOpiskeluoikeus(suoritus = korotettuSuoritus(alkup.oid), alkamispäivä = alkamispäivä), amiksenKorottaja)

          val korottamatonOo = makeOpiskeluoikeus(suoritus = korottamatonSuoritus).copy(oid = korotettuOo.oid)
          val linkitysMuokattuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus(alkup2.oid), alkamispäivä = alkamispäivä).copy(korotettuOo.oid)

          putOpiskeluoikeus(korottamatonOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenLinkitys())
          }
          putOpiskeluoikeus(linkitysMuokattuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenLinkitys())
          }
        }
      }

      "Alkuperäinen opiskeluoikeus" - {
        "Alkuperäinen opiskeluoikeus on oltava samalle oppijalle" in {
          putOpiskeluoikeus(makeOpiskeluoikeus(oppilaitos = Oppilaitos(MockOrganisaatiot.omnia), suoritus = ympäristöalanPerustutkintoValmis(), tila = Some(opiskeluoikeusValmistunut)), tyhjä)(
            verifyResponseStatusOk()
          )
          val eriOppijanAlkuperäinen = lastOpiskeluoikeusByHetu(tyhjä)

          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = eriOppijanAlkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          setupOppijaWithOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenOppija())
          }
        }

        "Alkuperäinen opiskeluoikeus on oltava valmistunut" in {
          val alkuperäinen = setupAndGetAlkuperäinen.copy(
            tila = AmmatillinenOpiskeluoikeudenTila(List(
              AmmatillinenOpiskeluoikeusjakso(longTimeAgo, opiskeluoikeusLäsnä, Some(valtionosuusRahoitteinen))
            ))
          )
          putOpiskeluoikeus(alkuperäinen, amiksenKorottaja)(
            verifyResponseStatusOk()
          )

          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenEiValmistunut())
          }
        }

        "Alkuperäisen opiskeluoikeuden suoritus on oltava korotusta vastaava ja korotukseen sopiva" in {
          resetFixtures()

          val perustutkinnonOpiskeluoikeus = setupAndGetAlkuperäinen

          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = perustutkinnonOpiskeluoikeus.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuYhteisenTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          val vääräDiaariSuorituksella = ympäristöalanPerustutkintoValmis().copy(
            koulutusmoduuli = AmmatillinenTutkintoKoulutus(
              tunniste = Koodistokoodiviite("361902", Some("Luonto- ja ympäristöalan perustutkinto"), "koulutus", None),
              perusteenDiaarinumero = Some("OPH-2524-2017"), // Oikea diaari olisi 62/011/2014
            )
          )

          putOpiskeluoikeus(perustutkinnonOpiskeluoikeus.copy(suoritukset = List(vääräDiaariSuorituksella)), amiksenKorottaja){
            verifyResponseStatusOk()
          }

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenSuoritusEiVastaava())
          }

          putOpiskeluoikeus(muuAmmatillinenKoulutusKokonaisuuksillaOpiskeluoikeus, amiksenKorottaja){
            verifyResponseStatusOk()
          }

          val muunAmmatillisenOpiskeluoikeus = lastOpiskeluoikeus(amiksenKorottaja.oid)
          makeOpiskeluoikeus(
            suoritus = korotettuSuoritus.copy(
              korotettuOpiskeluoikeusOid = muunAmmatillisenOpiskeluoikeus.oid
            ),
            alkamispäivä = alkamispäivä
          )

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenSuoritusEiVastaava())
          }

          resetFixtures()
        }

        "osasuorituksella väärä koulutusmoduulin tunniste" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = None
          )

          val korotettuOsasuoritusVääräTutkinnonOsa = osittaisenTutkinnonTutkinnonOsanSuoritus(k3, ammatillisetTutkinnonOsat, "100433", "Luonnossa ohjaaminen", 35).copy(
            korotettu = Some(korotettu)
          )
          val korotettuSuoritusVääräTutkinnonOsa = korotettuSuoritus.copy(
            osasuoritukset = Some(List(korotettuOsasuoritusVääräTutkinnonOsa))
          )
          val korotettuOoVääräTutkinnonOsa = makeOpiskeluoikeus(suoritus = korotettuSuoritusVääräTutkinnonOsa, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräTutkinnonOsa, amiksenKorottaja) {
            verifyResponseStatus(
              400,
              KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava(),
              KoskiErrorCategory.badRequest.validation.ammatillinen.liikaaSamojaTutkinnonOsia()
            )
          }
        }

        "osasuorituksella väärä koulutusmoduulin laajuus" in {
          val alkuperäinen = setupAndGetAlkuperäinenEiValidoida
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            koulutusmoduuli = AmmatillinenTutkintoKoulutus(
              Koodistokoodiviite("361902", Some("Luonto- ja ympäristöalan perustutkinto"), "koulutus", None),
              Some("6/011/2015") // rakennevalidaatiota ohittava diaarinumero
            ),
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = None
          )
          val korotettuOsasuoritusVääräLaajuus = osittaisenTutkinnonTutkinnonOsanSuoritus(k3, ammatillisetTutkinnonOsat, "100432", "Ympäristön hoitaminen", 34).copy(
            korotettu = Some(korotettu)
          )
          val korotettuSuoritusVääräLaajuus = korotettuSuoritus.copy(
            osasuoritukset = Some(List(korotettuOsasuoritusVääräLaajuus))
          )
          val korotettuOoVääräLaajuus = makeOpiskeluoikeus(suoritus = korotettuSuoritusVääräLaajuus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräLaajuus, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava())
          }
        }

        "osasuorituksella väärä koulutusmoduulin pakollisuus" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = None
          )
          val korotettuOsasuoritusVääräPakollisuus = osittaisenTutkinnonTutkinnonOsanSuoritus(k3, ammatillisetTutkinnonOsat, "100432", "Ympäristön hoitaminen", 35).copy(
            koulutusmoduuli = MuuValtakunnallinenTutkinnonOsa(tunniste = Koodistokoodiviite("100432", Some("Ympäristön hoitaminen"), "tutkinnonosat"), false, Some(LaajuusOsaamispisteissä(35))),
            korotettu = Some(korotettu)
          )
          val korotettuSuoritusVääräPakollisuus = korotettuSuoritus.copy(
            osasuoritukset = Some(List(korotettuOsasuoritusVääräPakollisuus))
          )
          val korotettuOoVääräPakollisuus = makeOpiskeluoikeus(suoritus = korotettuSuoritusVääräPakollisuus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräPakollisuus, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava())
          }
        }

        "korotuksella tyhjä aliosasuoritusten lista, vaikka alkuperäisellä on aliosasuorituksia" in {
          val alkuperäinen = setupAndGetAlkuperäinen

          val yhteisenTutkinnonOsanSuoritusIlmanOsaAlueita = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 12).copy(
            osasuoritukset = None
          )
          val korotettuSuoritusIlmanOsanOsaAlueita = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(yhteisenTutkinnonOsanSuoritusIlmanOsaAlueita))
          )
          val korotettuOoVääräTutkinnonOsa = makeOpiskeluoikeus(suoritus = korotettuSuoritusIlmanOsanOsaAlueita, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräTutkinnonOsa, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava())
          }
        }

        "aliosasuorituksella väärä koulutusmoduulin tunniste" in {
          val alkuperäinen = setupAndGetAlkuperäinenEiValidoida

          val korotettuYhteisenOsanOsaAlueenSuoritusVääräTutkinnonOsanOsaAlue = YhteisenTutkinnonOsanOsaAlueenSuoritus(
            koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
              PaikallinenKoodi("FY", "Fysiikka"), "Fysiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))
            ),
            arviointi = Some(List(arviointiKiitettävä)),
            korotettu = Some(korotettu)
          )
          val korotettuYhteisenTutkinnonOsanSuoritus = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 12).copy(
            osasuoritukset = Some(List(
              korotettuYhteisenOsanOsaAlueenSuoritusVääräTutkinnonOsanOsaAlue
            ) ++ defaultOsanOsaAlueenSuoritukset)
          )
          val korotettuSuoritusVääräTutkinnonOsa = ammatillisenTutkinnonOsittainenSuoritus.copy(
            koulutusmoduuli = AmmatillinenTutkintoKoulutus(
              Koodistokoodiviite("361902", Some("Luonto- ja ympäristöalan perustutkinto"), "koulutus", None),
              Some("6/011/2015") // rakennevalidaatiota ohittava diaarinumero
            ),
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(korotettuYhteisenTutkinnonOsanSuoritus))
          )
          val korotettuOoVääräTutkinnonOsa = makeOpiskeluoikeus(suoritus = korotettuSuoritusVääräTutkinnonOsa, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräTutkinnonOsa, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava())
          }
        }

        "aliosasuorituksella väärä laajuus" in {
          resetFixtures()

          val alkuperäinen = setupAndGetAlkuperäinenEiValidoida

          val korotettuYhteisenOsanOsaAlueenSuoritusVääräLaajuus = YhteisenTutkinnonOsanOsaAlueenSuoritus(
            koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(
              PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(4)) // LaajuusOsaamispisteissä(3)
            ),
            arviointi = Some(List(arviointiKiitettävä)),
            korotettu = Some(korotettu)
          )
          val korotettuYhteisenTutkinnonOsanSuoritus = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 12).copy(
            osasuoritukset = Some(List(
              korotettuYhteisenOsanOsaAlueenSuoritusVääräLaajuus
            ) ++ defaultOsanOsaAlueenSuoritukset)
          )
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            koulutusmoduuli = AmmatillinenTutkintoKoulutus(
              Koodistokoodiviite("361902", Some("Luonto- ja ympäristöalan perustutkinto"), "koulutus", None),
              Some("6/011/2015") // rakennevalidaatiota ohittava diaarinumero
            ),
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(korotettuYhteisenTutkinnonOsanSuoritus))
          )
          val korotettuOoVääräTutkinnonOsanOsaAlueenLaajuus = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräTutkinnonOsanOsaAlueenLaajuus, amiksenKorottaja) {
            verifyResponseStatus(
              400,
              KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava(),
              KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenLaajuus()
            )
          }

          val korotettuYhteisenTutkinnonOsanSuoritusVääräLaajuus = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 12).copy(
            osasuoritukset = Some(List(
              korotettuYhteisenOsanOsaAlueenSuoritus
            ))
          )
          val korotettuOoVääräTutkinnonOsanLaajuus = makeOpiskeluoikeus(
            suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
              koulutusmoduuli = AmmatillinenTutkintoKoulutus(
                Koodistokoodiviite("361902", Some("Luonto- ja ympäristöalan perustutkinto"), "koulutus", None),
                Some("6/011/2015") // rakennevalidaatiota ohittava diaarinumero
              ),
              korotettuOpiskeluoikeusOid = alkuperäinen.oid,
              korotettuKeskiarvo = Some(4.5),
              korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
              osasuoritukset = Some(List(korotettuYhteisenTutkinnonOsanSuoritusVääräLaajuus))
            ),
            alkamispäivä = alkamispäivä
          )

          putOpiskeluoikeus(korotettuOoVääräTutkinnonOsanLaajuus, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenLaajuus())
          }
        }

        "aliosasuorituksella väärä pakollisuus" in {
          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuYhteisenTutkinnonOsanSuoritus = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 9).copy(
            osasuoritukset = Some(List(
              YhteisenTutkinnonOsanOsaAlueenSuoritus(
                koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("MA", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                arviointi = Some(List(arviointiKiitettävä)),
                tunnustettu = Some(tunnustettu),
                korotettu = Some(korotettu)
              ),
              YhteisenTutkinnonOsanOsaAlueenSuoritus(
                koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
                arviointi = Some(List(arviointiKiitettävä)),
                tunnustettu = Some(tunnustettu)
              ),
              YhteisenTutkinnonOsanOsaAlueenSuoritus(
                koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = false, Some(LaajuusOsaamispisteissä(3))),
                arviointi = Some(List(arviointiKiitettävä)),
                tunnustettu = Some(tunnustettu)
              ),
              YhteisenTutkinnonOsanOsaAlueenSuoritus(
                koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("TVT", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(1))),
                arviointi = Some(List(arviointiKiitettävä.copy(päivä = date(2015, 1, 1)))),
                alkamispäivä = Some(date(2014, 1, 1)),
                tunnustettu = Some(tunnustettu),
                lisätiedot = Some(List(lisätietoOsaamistavoitteet))
              )
            )
            )
          )
          val korotettuSuoritusVääräLaajuus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(korotettuYhteisenTutkinnonOsanSuoritus))
          )
          val korotettuOoVääräTutkinnonOsa = makeOpiskeluoikeus(suoritus = korotettuSuoritusVääräLaajuus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOoVääräTutkinnonOsa, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava())
          }
        }

        "samalla koulutusmoduulin tunnisteella löytyy vähintään yhtä monta osasuoritusta alkuperäiseltä" in {
          resetFixtures()

          val alkuperäinen = setupAndGetAlkuperäinen
          val korotettuSuoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
            korotettuOpiskeluoikeusOid = alkuperäinen.oid,
            korotettuKeskiarvo = Some(4.5),
            korotettuKeskiarvoSisältääMukautettujaArvosanoja = Some(false),
            osasuoritukset = Some(List(
              korotettuTutkinnonOsanSuoritus,
              korotettuTutkinnonOsanSuoritus
            ))
          )
          val korotettuOo = makeOpiskeluoikeus(suoritus = korotettuSuoritus, alkamispäivä = alkamispäivä)

          putOpiskeluoikeus(korotettuOo, amiksenKorottaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.liikaaSamojaTutkinnonOsia())
          }
        }
      }
    }

    "Osatutkintotavoitteisen valmistuminen" - {
      val keskeneräinenOsaSuoritus = osittaisenTutkinnonOsaSuoritus.copy(arviointi = None)

      "Valmis osatutkintotavoitteinen keskeneräisellä ammatillisella tutkinnon osalla hylätään" in {
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
          osasuoritukset = Some(List(keskeneräinenOsaSuoritus))
        )
        val oo = makeOpiskeluoikeus(suoritus = suoritus, tila = Some(opiskeluoikeusValmistunut))
        setupOppijaWithOpiskeluoikeus(oo) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.osatutkintotavoitteisenValmistuminen())
        }
      }

      "Valmis osatutkintotavoitteinen keskeneräisellä yhteisellä tutkinnon osalla hylätään" in {
        val keskeneräinenYhteinenOsa = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 9).copy(
          arviointi = None,
          vahvistus = None,
          osasuoritukset = Some(List(
            YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))), arviointi = Some(List(arviointiKiitettävä))),
          ))
        )
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
          osasuoritukset = Some(List(keskeneräinenYhteinenOsa))
        )
        val oo = makeOpiskeluoikeus(suoritus = suoritus, tila = Some(opiskeluoikeusValmistunut))
        setupOppijaWithOpiskeluoikeus(oo) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.ammatillinen.osatutkintotavoitteisenValmistuminen())
        }
      }

      "Valmis osatutkintotavoitteinen valmiilla ammatillisella tutkinnon osalla hyväksytään" in {
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
          osasuoritukset = Some(List(osittaisenTutkinnonOsaSuoritus))
        )
        val oo = makeOpiskeluoikeus(suoritus = suoritus, tila = Some(opiskeluoikeusValmistunut))
        setupOppijaWithOpiskeluoikeus(oo) {
          verifyResponseStatusOk()
        }
      }

      "Valmis osatutkintotavoitteinen valmiilla yhteisellä tutkinnon osalla hyväksytään" in {
        val yhteinenOsa = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 9).copy(osasuoritukset = Some(List(
          YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))), arviointi = Some(List(arviointiKiitettävä))),
          YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("FY", "Fysiikka"), "Fysiikan opinnot", pakollinen = false, Some(LaajuusOsaamispisteissä(6))), arviointi = Some(List(arviointiKiitettävä))),
        )))
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(
          osasuoritukset = Some(List(yhteinenOsa))
        )
        val oo = makeOpiskeluoikeus(suoritus = suoritus, tila = Some(opiskeluoikeusValmistunut))
        setupOppijaWithOpiskeluoikeus(oo) {
          verifyResponseStatusOk()
        }
      }

      "Valmis osatutkintotavoitteinen kuoriopiskeluoikeudella (ostettu) keskeneräisellä osasuorituksella hyväksytään" in {
        val stadinOpiskeluoikeus: AmmatillinenOpiskeluoikeus = createOpiskeluoikeus(defaultHenkilö, defaultOpiskeluoikeus, user = stadinAmmattiopistoJaOppisopimuskeskusTallentaja, resetFixtures = true)
        val kuoriOpiskeluoikeus = createLinkitetytOpiskeluoikeudet(stadinOpiskeluoikeus, MockOrganisaatiot.omnia).copy(
          tila = AmmatillinenOpiskeluoikeudenTila(
            stadinOpiskeluoikeus.tila.opiskeluoikeusjaksot ++ List(
              AmmatillinenOpiskeluoikeusjakso(date(2023, 12, 31), opiskeluoikeusValmistunut, Some(valtionosuusRahoitteinen))
            )
          ),
          suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(
            osasuoritukset = Some(List(keskeneräinenOsaSuoritus))
          ))
        )
        putOpiskeluoikeus(kuoriOpiskeluoikeus)(verifyResponseStatusOk())
      }
    }

    "Yhteisen tutkinnon osan laajuus" - {
      val matematiikka3 = YhteisenTutkinnonOsanOsaAlueenSuoritus(
        koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))),
        arviointi = Some(List(arviointiKiitettävä))
      )
      val fysiikka2 = YhteisenTutkinnonOsanOsaAlueenSuoritus(
        koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("FY", "Fysiikka"), "Fysiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(2))),
        arviointi = Some(List(arviointiKiitettävä))
      )
      val fysiikka6 = YhteisenTutkinnonOsanOsaAlueenSuoritus(
        koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("FY", "Fysiikka"), "Fysiikan opinnot", pakollinen = false, Some(LaajuusOsaamispisteissä(6))),
        arviointi = Some(List(arviointiKiitettävä))
      )

      def ytoSuoritusWithLaajuus(parentLaajuus: Int, osaAlueet: Option[List[YhteisenTutkinnonOsanOsaAlueenSuoritus]]) =
        yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", parentLaajuus).copy(osasuoritukset = osaAlueet)

      "Osa-alueiden laajuuksien summa vastaa yhteisen tutkinnon osan laajuutta" in {
        val yto = ytoSuoritusWithLaajuus(9, Some(List(matematiikka3, fysiikka6)))
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(osasuoritukset = Some(List(yto)))
        setupOppijaWithOpiskeluoikeus(makeOpiskeluoikeus(suoritus = suoritus)) {
          verifyResponseStatusOk()
        }
      }

      "Osa-alueiden laajuuksien summa ei vastaa yhteisen tutkinnon osan laajuutta" in {
        val yto = ytoSuoritusWithLaajuus(15, Some(List(matematiikka3, fysiikka2)))
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(osasuoritukset = Some(List(yto)))
        setupOppijaWithOpiskeluoikeus(makeOpiskeluoikeus(suoritus = suoritus)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.laajuudet.osasuoritustenLaajuuksienSumma(
            "Yhteisen tutkinnon osan 'Matemaattis-luonnontieteellinen osaaminen' laajuus 15.0 ei vastaa osa-alueiden laajuuksien summaa 5.0"
          ))
        }
      }

      "Validointi skipataan kun yhteistä tutkinnon osaa ei ole arvioitu" in {
        val yto = ytoSuoritusWithLaajuus(15, Some(List(matematiikka3, fysiikka2))).copy(
          arviointi = None,
          vahvistus = None
        )
        val suoritus = osittainenSuoritusKesken.copy(osasuoritukset = Some(List(yto)))
        setupOppijaWithOpiskeluoikeus(makeOpiskeluoikeus(suoritus = suoritus)) {
          verifyResponseStatusOk()
        }
      }

      "Validointi skipataan kun yhteisellä tutkinnon osalla ei ole osa-alueita" in {
        val yto = ytoSuoritusWithLaajuus(9, None)
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(osasuoritukset = Some(List(yto)))
        setupOppijaWithOpiskeluoikeus(makeOpiskeluoikeus(suoritus = suoritus)) {
          verifyResponseStatusOk()
        }
      }

      "Validointi skipataan kun yhteisellä tutkinnon osalla ei ole laajuutta" in {
        val ytoIlmanLaajuutta = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 5).copy(
          koulutusmoduuli = YhteinenTutkinnonOsa(
            tunniste = Koodistokoodiviite("101054", Some("Matemaattis-luonnontieteellinen osaaminen"), "tutkinnonosat"),
            pakollinen = true,
            laajuus = None
          ),
          osasuoritukset = Some(List(matematiikka3, fysiikka2))
        )
        val suoritus = ammatillisenTutkinnonOsittainenSuoritus.copy(osasuoritukset = Some(List(ytoIlmanLaajuutta)))
        setupOppijaWithOpiskeluoikeus(makeOpiskeluoikeus(suoritus = suoritus)) {
          verifyResponseStatusOk()
        }
      }
    }
  }

  private def createLinkitetytOpiskeluoikeudet(kuoriOpiskeluoikeus: AmmatillinenOpiskeluoikeus, pihviOppilaitos: Oid) = {
    val pihviOpiskeluoikeus = makeOpiskeluoikeus(oppilaitos = Oppilaitos(pihviOppilaitos)).copy(
      suoritukset = List(ammatillisenTutkinnonOsittainenSuoritus.copy(toimipiste = OidOrganisaatio(pihviOppilaitos))),
      sisältyyOpiskeluoikeuteen = Some(SisältäväOpiskeluoikeus(kuoriOpiskeluoikeus.oppilaitos.get, kuoriOpiskeluoikeus.oid.get))
    )
    createOpiskeluoikeus(defaultHenkilö, pihviOpiskeluoikeus, user = omniaTallentaja)
    kuoriOpiskeluoikeus.copy(
      versionumero = None,
      ostettu = true,
      oppilaitos = None,
      koulutustoimija = None
    )
  }

  private def vahvistus(date: LocalDate) = {
    Some(HenkilövahvistusValinnaisellaPaikkakunnalla(date, Some(helsinki), stadinOpisto, List(Organisaatiohenkilö("Teppo Testaaja", "rehtori", stadinOpisto))))
  }


  private def vahvistusValinnaisellaTittelillä(date: LocalDate) = {
    Some(HenkilövahvistusValinnaisellaTittelilläJaValinnaisellaPaikkakunnalla(date, Some(helsinki), stadinOpisto, List(OrganisaatiohenkilöValinnaisellaTittelillä("Teppo Testaaja", Some("rehtori"), stadinOpisto))))
  }

  private def arviointiHyvä(päivä: LocalDate = date(2015, 1, 1)): Some[List[AmmatillinenArviointi]] = Some(List(AmmatillinenArviointi(Koodistokoodiviite("2", "arviointiasteikkoammatillinent1k3"), päivä)))

  private lazy val stadinOpisto: OidOrganisaatio = OidOrganisaatio(MockOrganisaatiot.stadinAmmattiopisto)

  private lazy val laajuus = LaajuusOsaamispisteissä(35)

  private lazy val tutkinnonOsaAutoala: MuuValtakunnallinenTutkinnonOsa = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite("100023", "tutkinnonosat"), true, Some(laajuus))

  private lazy val tutkinnonOsa: MuuValtakunnallinenTutkinnonOsa = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite("100432", "tutkinnonosat"), true, Some(laajuus))

  private lazy val tutkinnonSuoritustapaNäyttönä = Koodistokoodiviite("naytto", "ammatillisentutkinnonsuoritustapa")

  private lazy val osittaisenTutkinnonOsaSuoritus = MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(
    koulutusmoduuli = tutkinnonOsa,
    toimipiste = Some(OidOrganisaatio("1.2.246.562.10.42456023292", Some("Stadin ammatti- ja aikuisopisto, Lehtikuusentien toimipaikka"))),
    arviointi = arviointiHyvä(),
    tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
  )

  private lazy val tutkinnonOsanSuoritusAutoala = MuunAmmatillisenTutkinnonOsanSuoritus(
    koulutusmoduuli = tutkinnonOsaAutoala,
    toimipiste = Some(OidOrganisaatio("1.2.246.562.10.42456023292", Some("Stadin ammatti- ja aikuisopisto, Lehtikuusentien toimipaikka"))),
    arviointi = arviointiHyvä(),
    tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
  )

  private lazy val paikallinenTutkinnonOsa = PaikallinenTutkinnonOsa(
    PaikallinenKoodi("1", "paikallinen osa"), "Paikallinen tutkinnon osa", false, Some(laajuus)
  )

  private lazy val paikallinenTutkinnonOsaSuoritus = MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(
    koulutusmoduuli = paikallinenTutkinnonOsa,
    toimipiste = Some(OidOrganisaatio("1.2.246.562.10.42456023292", Some("Stadin ammatti- ja aikuisopisto, Lehtikuusentien toimipaikka"))),
    arviointi = arviointiHyvä(),
    tutkinnonOsanRyhmä = vapaavalintaisetTutkinnonOsat
  )

  private lazy val yhteisenTutkinnonOsanSuoritus = yhteisenOsittaisenTutkinnonTutkinnonOsansuoritus(k3, yhteisetTutkinnonOsat, "101054", "Matemaattis-luonnontieteellinen osaaminen", 8).copy(osasuoritukset = Some(List(
    YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = PaikallinenAmmatillisenTutkinnonOsanOsaAlue(PaikallinenKoodi("MA", "Matematiikka"), "Matematiikan opinnot", pakollinen = true, Some(LaajuusOsaamispisteissä(3))), arviointi = Some(List(arviointiKiitettävä))),
    YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite("FK", "ammatillisenoppiaineet"), pakollinen = true, Some(LaajuusOsaamispisteissä(2))), arviointi = Some(List(arviointiKiitettävä)))
  )))

  private def setupOppijaWithTutkinnonOsaSuoritus[A](tutkinnonOsaSuoritus: OsittaisenAmmatillisenTutkinnonOsanSuoritus)(f: => A) = {
    mitätöiOppijanKaikkiOpiskeluoikeudet(defaultHenkilö)
    putTutkinnonOsaSuoritus(tutkinnonOsaSuoritus)(f)
  }

  private def putTutkinnonOsaSuoritus[A](tutkinnonOsaSuoritus: OsittaisenAmmatillisenTutkinnonOsanSuoritus)(f: => A) = {
    val s = osittainenSuoritusKesken.copy(osasuoritukset = Some(List(tutkinnonOsaSuoritus)))

    putTutkintoSuoritus(s)(f)
  }

  private def setupOppijaWithTutkintoSuoritus[A](suoritus: AmmatillisenTutkinnonOsittainenSuoritus, henkilö: Henkilö = defaultHenkilö, headers: Headers = authHeaders() ++ jsonContent)(f: => A): A = {
    mitätöiOppijanKaikkiOpiskeluoikeudet(henkilö)
    putTutkintoSuoritus(suoritus, henkilö, headers)(f)
  }

  private def putTutkintoSuoritus[A](suoritus: AmmatillisenTutkinnonOsittainenSuoritus, henkilö: Henkilö = defaultHenkilö, headers: Headers = authHeaders() ++ jsonContent)(f: => A): A = {
    val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(suoritus))

    putOppija(makeOppija(henkilö, List(JsonSerializer.serializeWithRoot(opiskeluoikeus))), headers)(f)
  }

  def opiskeluoikeusWithPerusteenDiaarinumero(diaari: Option[String]) = defaultOpiskeluoikeus.copy(suoritukset = List(osittainenSuoritusKesken.copy(
    koulutusmoduuli = osittainenSuoritusKesken.koulutusmoduuli.copy(perusteenDiaarinumero = diaari),
    osasuoritukset = Some(List(
      osittaisenTutkinnonTutkinnonOsanSuoritus(k3, ammatillisetTutkinnonOsat, "100432", "Ympäristön hoitaminen", 35)
    ))
  )))

  override def vääräntyyppisenPerusteenDiaarinumero: String = "60/011/2015"
  override def vääräntyyppisenPerusteenId: Long = 1372910
  def eperusteistaLöytymätönValidiDiaarinumero: String = "13/011/2009"
}
