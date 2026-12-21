package fi.oph.koski.eperusteetvalidation

import com.typesafe.config.Config
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koodisto.KoodistoViitePalvelu
import fi.oph.koski.log.Logging
import fi.oph.koski.schema._
import fi.oph.koski.tutkinto.Koulutustyyppi._
import fi.oph.koski.tutkinto.{Koulutustyyppi, _}
import fi.oph.koski.util.ChainingSyntax._

import java.time.LocalDate
import scala.collection.mutable.ArrayBuffer

case class TutkintoRakenneValidator(tutkintoRepository: TutkintoRepository, koodistoViitePalvelu: KoodistoViitePalvelu, config: Config)
  extends EPerusteetValidationUtils(tutkintoRepository, koodistoViitePalvelu) with Logging {

  def validate(suoritus: PäätasonSuoritus, alkamispäiväLäsnä: Option[LocalDate], vaadittuPerusteenVoimassaolopäivä: LocalDate, oo: KoskeenTallennettavaOpiskeluoikeus): HttpStatus = {
    validateTutkintoRakenne(suoritus, alkamispäiväLäsnä, vaadittuPerusteenVoimassaolopäivä, oo)
      .onSuccess(validateDiaarinumerollinenAmmatillinen(suoritus, vaadittuPerusteenVoimassaolopäivä))
      .onSuccess(validatePaikalliseenTutkinnonOsaanLiittyvänTutkinnonOsaaPienemmänKokonaisuudenSuoritus(suoritus, vaadittuPerusteenVoimassaolopäivä))
  }

  private def validateTutkintoRakenne(
    suoritus: PäätasonSuoritus,
    alkamispäiväLäsnä: Option[LocalDate],
    vaadittuPerusteenVoimassaolopäivä: LocalDate,
    oo: KoskeenTallennettavaOpiskeluoikeus): HttpStatus = {
    suoritus match {
      case tutkintoSuoritus: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonSuoritus =>
        validateKoulutustyypitJaHaeRakenteet(tutkintoSuoritus.koulutusmoduuli, Some(ammatillisetKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä), Some(tutkintoSuoritus)) match {
          case Left(status) => status
          case Right(rakenteet) =>
            HttpStatus.fold {
              validateOsaamisalatJaTutkintonimikkeet(rakenteet, tutkintoSuoritus.osaamisala.toList.flatten.map(_.osaamisala), tutkintoSuoritus.tutkintonimike.toList.flatten)
            }.onSuccess(HttpStatus.fold(suoritus.osasuoritusLista.map {
              case osaSuoritus: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsanSuoritus =>
                HttpStatus.fold(osaSuoritus.koulutusmoduuli match {
                  case osa: ValtakunnallinenTutkinnonOsa =>
                    HttpStatus.fold(
                      HttpStatus.fold {
                        val tulokset = rakenteet.map(rakenne =>
                          validateTutkinnonOsa(
                            osaSuoritus,
                            osa,
                            rakenne,
                            tutkintoSuoritus.suoritustapa,
                            alkamispäiväLäsnä,
                            vaadittuPerusteenVoimassaolopäivä,
                            oo,
                            suoritus
                          )
                        )
                        if (tulokset.exists(_.isOk)) {
                          List(HttpStatus.ok)
                        } else {
                          tulokset
                        }
                      },
                      osaSuoritus.tutkinto.flatMap(_.perusteenDiaarinumero)
                        .map(diaari => validateToisestaTutkinnostaPerusteVoimassa(osaSuoritus, diaari, rakenteet))
                        .getOrElse(HttpStatus.ok)
                    )
                  case osa: PaikallinenTutkinnonOsa =>
                    osaSuoritus.tutkinto.flatMap(_.perusteenDiaarinumero) match {
                      case Some(_) => validatePaikallinenTutkinnonOsaToisestaTutkinnosta(osa, rakenteet)
                      case None => HttpStatus.ok
                    }
                  case osa: KorkeakouluopinnotTutkinnonOsa =>
                    HttpStatus.ok
                  case osa: JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa =>
                    HttpStatus.ok
                }, validateTutkintoField(tutkintoSuoritus, osaSuoritus))
            }))
        }
      case n: NäyttötutkintoonValmistavanKoulutuksenSuoritus =>
        HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(n.tutkinto, Some(ammatillisetKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä)))
      case suoritus: AikuistenPerusopetuksenOppimääränSuoritus =>
        HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(suoritus.koulutusmoduuli, Some(List(aikuistenPerusopetus)), Some(vaadittuPerusteenVoimassaolopäivä), Some(suoritus)))
      case suoritus: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus =>
        validateKoulutustyypitJaHaeRakenteet(
          suoritus.koulutusmoduuli,
          Some(ammatillisetKoulutustyypit),
          Some(vaadittuPerusteenVoimassaolopäivä),
          Some(suoritus)
        ) match {
          case Left(status) => status
          case Right(rakenteet) =>
            HttpStatus.fold {
              validateOsaamisalatJaTutkintonimikkeet(rakenteet, suoritus.osaamisala.toList.flatten.map(_.osaamisala), suoritus.tutkintonimike.toList.flatten)
            }.onSuccess(
              HttpStatus.fold(
                suoritus.osasuoritukset.toList.flatten.map {
                  case osaSuoritus: MannerSuomenTaiAhvenanmaanOsittaisenAmmatillisenTutkinnonOsanSuoritus =>
                    HttpStatus.fold(osaSuoritus.koulutusmoduuli match {
                      case osa: ValtakunnallinenTutkinnonOsa =>
                        HttpStatus.fold(
                          HttpStatus.fold {
                            val tulokset = rakenteet.map(rakenne =>
                              validateTutkinnonOsa(
                                osaSuoritus,
                                osa,
                                rakenne,
                                suoritus.suoritustapa,
                                alkamispäiväLäsnä,
                                vaadittuPerusteenVoimassaolopäivä,
                                oo,
                                suoritus
                              )
                            )
                            if (tulokset.exists(_.isOk)) {
                              List(HttpStatus.ok)
                            } else {
                              tulokset
                            }
                          },
                          osaSuoritus.tutkinto.flatMap(_.perusteenDiaarinumero)
                            .map(diaari => validateToisestaTutkinnostaPerusteVoimassa(osaSuoritus, diaari, rakenteet))
                            .getOrElse(HttpStatus.ok)
                        )
                      case osa: PaikallinenTutkinnonOsa =>
                        osaSuoritus.tutkinto.flatMap(_.perusteenDiaarinumero) match {
                          case Some(_) => validatePaikallinenTutkinnonOsaToisestaTutkinnosta(osa, rakenteet)
                          case None => HttpStatus.ok
                        }
                      case osa: KorkeakouluopinnotTutkinnonOsa =>
                        HttpStatus.ok
                      case osa: JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa =>
                        HttpStatus.ok
                    }, validateTutkintoField(suoritus, osaSuoritus))
                }
              )
            )
        }
      case suoritus: AmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus =>
        if (suoritus.osasuoritusLista.nonEmpty) {
          val diaarinumerot = suoritus.osasuoritusLista.flatMap(_.tutkinto.perusteenDiaarinumero).distinct
          val kaikkiRakenteet = diaarinumerot.flatMap(diaarinumero => tutkintoRepository.findPerusteRakenteet(diaarinumero, Some(vaadittuPerusteenVoimassaolopäivä)))
          HttpStatus.fold(
            suoritus.osaamisala.toList.flatten.map(o => validateOsaamisala(o.osaamisala, kaikkiRakenteet))
              ++ suoritus.tutkintonimike.toList.flatten.map(t => validateTutkintonimike(t, kaikkiRakenteet))
              ++ suoritus.osasuoritusLista.map {
                case os if os.tunnustettu.isDefined => validateTutkinnonOsanTutkinto(os, None)
                case os => validateTutkinnonOsanTutkinto(os, Some(vaadittuPerusteenVoimassaolopäivä))
              }
          ).onSuccess(
            HttpStatus.fold(
              suoritus
                .osasuoritusLista
                // Suodata pois vapaavalintaiset tai yksilöllisesti tutkintoa laajentavat osat, ei validoida rakennetta
                .filterNot(os => os.tutkinnonOsanRyhmä.exists(ryhmä => List("3", "4").contains(ryhmä.koodiarvo)))
                .flatMap { os => os.koulutusmoduuli match {
                  case osa: ValtakunnallinenTutkinnonOsa =>
                    val tutkinnonRakenteet = os.tunnustettu match {
                      case None => os.tutkinto.perusteenDiaarinumero.map(d => tutkintoRepository.findPerusteRakenteet(d, Some(vaadittuPerusteenVoimassaolopäivä)))
                      case Some(_) => os.tutkinto.perusteenDiaarinumero.map(d => tutkintoRepository.findPerusteRakenteet(d, None))
                    }

                    val tulokset = tutkinnonRakenteet.getOrElse(List.empty)
                      .filter(r => os.tutkinto.perusteenDiaarinumero.contains(r.diaarinumero))
                      .map { rakenne =>
                        val suoritusTapaJaRakenne = rakenne.findSuoritustapaJaRakenne(suoritus.suoritustapa)
                          .orElse {
                            // Jos reformin mukainen suoritus, mutta vastaavan suoritustavan mukaista rakennetta ei löydy, päätellään toinen suoritustapa
                            if (suoritus.suoritustapa == Suoritustapa.reformi) rakenne.koulutustyyppi match {
                              case Koulutustyyppi.ammattitutkinto | Koulutustyyppi.erikoisammattitutkinto => rakenne.findSuoritustapaJaRakenne(Suoritustapa.naytto)
                              case k if Koulutustyyppi.ammatillisenPerustutkinnonTyypit.contains(k) => rakenne.findSuoritustapaJaRakenne(Suoritustapa.ops)
                              case _ => None
                            } else None
                          }

                        suoritusTapaJaRakenne match {
                          case Some(suoritustapaJaRakenne) =>
                            findTutkinnonOsa(suoritustapaJaRakenne, osa.tunniste) match {
                              case None =>
                                KoskiErrorCategory.badRequest.validation.rakenne.tuntematonTutkinnonOsa(s"Tutkinnon osa ${osa.tunniste.nimi.map(_.get("fi")).getOrElse("")}(${osa.tunniste.koodiarvo}) ei löydy tutkintorakenteesta perusteelle ${rakenne.diaarinumero} (${rakenne.id})")
                              case Some(tutkinnonOsa) =>
                                validateLaajuusJaOsaAlueet(os, tutkinnonOsa, oo, suoritus, rakenne)
                            }
                          case None =>
                            KoskiErrorCategory.badRequest.validation.rakenne.suoritustapaaEiLöydyRakenteesta(s"Suoritustapaa ei löydy tutkinnon rakenteesta perusteelle ${rakenne.diaarinumero} (${rakenne.id})")
                        }
                      }
                    val rakenneValidointi = if (tulokset.exists(_.isOk)) {
                      List(HttpStatus.ok)
                    } else {
                      tulokset
                    }
                    val osanTutkinnonRakenteet = os.tutkinto.perusteenDiaarinumero
                      .map(d => tutkintoRepository.findPerusteRakenteet(d, None))
                      .getOrElse(List.empty)
                    val perusteVoimassaValidointi = os.tutkinto.perusteenDiaarinumero match {
                      case Some(diaari) => List(validateToisestaTutkinnostaPerusteVoimassa(os, diaari, osanTutkinnonRakenteet))
                      case None => List(HttpStatus.ok)
                    }
                    rakenneValidointi ++ perusteVoimassaValidointi
                  case osa: PaikallinenTutkinnonOsa =>
                    os.tutkinto.perusteenDiaarinumero match {
                      case Some(diaari) =>
                        val osanTutkinnonRakenteet = tutkintoRepository.findPerusteRakenteet(diaari, None)
                        List(validatePaikallinenTutkinnonOsaToisestaTutkinnosta(osa, osanTutkinnonRakenteet))
                      case None => List(HttpStatus.ok)
                    }
                  case _ => List(HttpStatus.ok)
                }
              }
            )
          )
        } else HttpStatus.ok
      case s: LukionPäätasonSuoritus2019 =>
        HttpStatus.justStatus(
          validateKoulutustyypitJaHaeRakenteet(s.koulutusmoduuli, Some(lukionKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä))
        ).onSuccess(validateLukio2019Diaarinumero(s))
      case s: TaiteenPerusopetuksenPäätasonSuoritus =>
        HttpStatus.justStatus(
          validateKoulutustyypitJaHaeRakenteet(s.koulutusmoduuli, Some(List(taiteenperusopetus)), Some(vaadittuPerusteenVoimassaolopäivä))
        ).onSuccess(validateTaiteenPerusopetuksenPerusteenDiaarinumero2017(s))
      case _ =>
        suoritus.koulutusmoduuli match {
          case d: Esiopetus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(esiopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: AikuistenPerusopetus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(aikuistenPerusopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: AikuistenPerusopetuksenAlkuvaihe =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(aikuistenPerusopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case _: AhvenanmaanPerusopetus | _: AhvenanmaanPerusopetuksenLuokkaAste =>
            // Ahvenanmaan OPS (ÅLR2020/9841) ei ole julkisena ePerusteissa, joten diaarinumerovalidointia ei tehdä.
            HttpStatus.ok
          case d: PerusopetuksenDiaarinumerollinenKoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(perusopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: PerusopetukseenValmistavaOpetus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(perusopetukseenValmistava)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: PerusopetuksenLisäopetus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(perusopetuksenLisäopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: AikuistenPerusopetuksenOppiaine =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(aikuistenPerusopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: NuortenPerusopetuksenOppiaine =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(perusopetus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: LukionOppimäärä =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(lukionKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä))).onSuccess(validateLukio2015Diaarinumero(d))
          case d: LukioonValmistavaKoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(luvaKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä)))
          // Valmassa erikoistapauksena hyväksytään valmistuminen pidempään TUVA-siirtymän vuoksi
          // Katso myös EPerusteisiinPerustuvaValidation.validatePerusteVoimassa
          case d: ValmaKoulutus if vaadittuPerusteenVoimassaolopäivä.isBefore(LocalDate.of(2022, 7, 31)) =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(valmaKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: ValmaKoulutus if vaadittuPerusteenVoimassaolopäivä.isBefore(LocalDate.of(2023, 6, 1)) =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(valmaKoulutustyypit), Some(LocalDate.of(2022, 7, 31))))
          case d: ValmaKoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(valmaKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: TelmaKoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(telma)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: LukionOppiaine =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(lukionKoulutustyypit), Some(vaadittuPerusteenVoimassaolopäivä))).onSuccess(validateLukio2015Diaarinumero(d))
          case d: TutkintokoulutukseenValmentavanKoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(tuva)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: OppivelvollisilleSuunnattuVapaanSivistystyönKoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(vapaanSivistystyönVapaatavoitteinenKoulutus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: VapaanSivistystyönLukutaitokoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(vstlukutaitokoulutus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: VapaanSivistystyönMaahanmuuttajienKotoutumiskoulutus =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(vapaanSivistystyönMaahanmuuttajienKotoutumisKoulutus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: VSTKotoutumiskoulutus2022 =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, Some(List(vapaanSivistystyönMaahanmuuttajienKotoutumisKoulutus)), Some(vaadittuPerusteenVoimassaolopäivä)))
          case d: Diaarinumerollinen =>
            HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(d, None, Some(vaadittuPerusteenVoimassaolopäivä)))
          case _ => HttpStatus.ok
        }
    }
  }

  private def toisestaTutkinnostaValidaatiotKoskevat(rakenne: TutkintoRakenne): Boolean = {
    val koulutustyyppi = rakenne.koulutustyyppi
    val rajapäivä = if (ammatillisenPerustutkinnonTyypit.contains(koulutustyyppi)) {
      Some(LocalDate.of(2026, 8, 1))
    } else if (ammatillisetKoulutustyypit.contains(koulutustyyppi)) {
      Some(LocalDate.of(2025, 8, 1))
    } else {
      None
    }
    rajapäivä.exists(päivä => rakenne.voimassaoloAlkaa.exists(!_.isBefore(päivä)))
  }

  private def validatePaikallinenTutkinnonOsaToisestaTutkinnosta(
    osa: PaikallinenTutkinnonOsa,
    päätasonTutkinnonRakenteet: List[TutkintoRakenne]
  ): HttpStatus = {
    if (päätasonTutkinnonRakenteet.exists(toisestaTutkinnostaValidaatiotKoskevat)) {
      KoskiErrorCategory.badRequest.validation.rakenne.paikallinenTutkinnonOsaToisestaTutkinnosta(
        s"Paikallista tutkinnon osaa '${osa.tunniste.nimi.get("fi")}' ei voi merkitä tutkinnon osaksi toisesta tutkinnosta."
      )
    } else {
      HttpStatus.ok
    }
  }

  private def validateToisestaTutkinnostaPerusteVoimassa(
    osaSuoritus: Suoritus,
    toisestaTutkinnnostaDiaarinumero: String,
    päätasonTutkinnonRakenteet: List[TutkintoRakenne]
  ): HttpStatus = {
    if (päätasonTutkinnonRakenteet.exists(toisestaTutkinnostaValidaatiotKoskevat)) {
      val arviointipäivä = osaSuoritus.arviointi.toList.flatten.flatMap(_.arviointipäivä).sorted.lastOption
      arviointipäivä match {
        case Some(päivä) =>
          val voimassaolevatRakenteet = tutkintoRepository.findPerusteRakenteet(toisestaTutkinnnostaDiaarinumero, Some(päivä))
          if (voimassaolevatRakenteet.nonEmpty) {
            HttpStatus.ok
          } else {
            KoskiErrorCategory.badRequest.validation.rakenne.perusteEiVoimassa(
              s"Tutkinnon osan '${osaSuoritus.koulutusmoduuli.nimi.get("fi")}' perusteen $toisestaTutkinnnostaDiaarinumero tulee olla voimassa tai siirtymäajalla arviointipäivänä $päivä."
            )
          }
        case None => HttpStatus.ok
      }
    } else {
      HttpStatus.ok
    }
  }

  private def validateTutkintoField(
    tutkintoSuoritus: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus,
    osaSuoritus: MahdollisestiToiseenTutkintoonLiittyväTutkinnonOsanSuoritus
  ): HttpStatus = (tutkintoSuoritus.koulutusmoduuli.perusteenDiaarinumero, osaSuoritus.tutkinto.flatMap(_.perusteenDiaarinumero)) match {
    case (Some(tutkinnonDiaari), Some(osanDiaari)) if tutkinnonDiaari == osanDiaari =>
      KoskiErrorCategory.badRequest.validation.rakenne.samaTutkintokoodi(s"Tutkinnon osalle ${osaSuoritus.koulutusmoduuli.tunniste} on merkitty tutkinto, jossa on sama diaarinumero $tutkinnonDiaari kuin tutkinnon suorituksessa")
    case _ =>
      HttpStatus.ok
  }

  private def validateKoulutustyypitJaHaeRakenteet(
    tutkinto: Diaarinumerollinen,
    koulutustyypit: Option[List[Koulutustyyppi.Koulutustyyppi]],
    vaadittuPerusteenVoimassaolopäivä: Option[LocalDate],
    suoritusVirheilmoitukseen: Option[PäätasonSuoritus] = None
  ): Either[HttpStatus, List[TutkintoRakenne]] = {
    validateDiaarinumero(tutkinto.perusteenDiaarinumero)
      .flatMap { diaarinumero =>
        if (onKoodistossa(diaarinumero)) {
          Left(KoskiErrorCategory.ok())
        } else {
          tutkintoRepository.findPerusteRakenteet(diaarinumero, vaadittuPerusteenVoimassaolopäivä) match {
            case Nil => {
              logger.warn(s"Opiskeluoikeuden voimassaoloaikana voimassaolevaa tutkinnon perustetta ei löydy diaarinumerolla " + diaarinumero + " eperusteista eikä koskikoulutustendiaarinumerot-koodistosta")
              Left(KoskiErrorCategory.badRequest.validation.rakenne.tuntematonDiaari(s"Opiskeluoikeuden voimassaoloaikana voimassaolevaa tutkinnon perustetta ei löydy diaarinumerolla " + diaarinumero))
            }
            case rakenteet =>
              koulutustyypit match {
                case Some(koulutustyypit) if !rakenteet.exists(rakenne => koulutustyypit.contains(rakenne.koulutustyyppi)) =>
                  val tyyppiStr = suoritusVirheilmoitukseen.getOrElse(tutkinto) match {
                    case p: Product => p.productPrefix
                    case x: AnyRef => x.getClass.getSimpleName
                  }
                  Left(KoskiErrorCategory.badRequest.validation.rakenne.vääräKoulutustyyppi(
                    rakenteet.map(rakenne =>
                      s"Suoritukselle $tyyppiStr ei voi käyttää opiskeluoikeuden voimassaoloaikana voimassaollutta perustetta ${rakenne.diaarinumero} (${rakenne.id}), jonka koulutustyyppi on ${Koulutustyyppi.describe(rakenne.koulutustyyppi)}. "
                    ).mkString +
                      s"Tälle suoritukselle hyväksytyt perusteen koulutustyypit ovat ${koulutustyypit.map(Koulutustyyppi.describe).mkString(", ")}."
                  ))
                case _ =>
                  Right(rakenteet)
              }
          }
        }
      }
  }

  private def validateDiaarinumerollinenAmmatillinen(suoritus: PäätasonSuoritus, vaadittuPerusteenVoimassaolopäivä: LocalDate) = suoritus.koulutusmoduuli match {
    case koulutusmoduuli: Diaarinumerollinen if suoritus.isInstanceOf[AmmatillinenPäätasonSuoritus] || suoritus.isInstanceOf[MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus] =>
      validateKoulutusmoduulinTunniste(koulutusmoduuli.tunniste, koulutusmoduuli.perusteenDiaarinumero, vaadittuPerusteenVoimassaolopäivä)
    case _ => HttpStatus.ok
  }

  private def validatePaikalliseenTutkinnonOsaanLiittyvänTutkinnonOsaaPienemmänKokonaisuudenSuoritus(suoritus: PäätasonSuoritus, vaadittuPerusteenVoimassaolopäivä: LocalDate) = HttpStatus.fold(
    suoritus.rekursiivisetOsasuoritukset.map {
      case os: PaikalliseenTutkinnonOsaanLiittyvänTutkinnonOsaaPienemmänKokonaisuudenSuoritus if os.liittyyTutkintoon.perusteenDiaarinumero.isDefined =>
        validateKoulutusmoduulinTunniste(os.liittyyTutkintoon.tunniste, os.liittyyTutkintoon.perusteenDiaarinumero, vaadittuPerusteenVoimassaolopäivä)
      case _ => HttpStatus.ok
    })

  private def validateKoulutusmoduulinTunniste(tunniste: KoodiViite, diaariNumero: Option[String], vaadittuPerusteenVoimassaolopäivä: LocalDate) = diaariNumero match {
    case None => KoskiErrorCategory.badRequest.validation.rakenne.diaariPuuttuu()
    case Some(diaari) if onKoodistossa(diaari) =>
      HttpStatus.ok
    case Some(diaari) =>
      val koulutukset = tutkintoRepository.findPerusteRakenteet(diaari, Some(vaadittuPerusteenVoimassaolopäivä)).flatMap(_.koulutukset.map(_.koodiarvo))
      HttpStatus.validate(koulutukset.isEmpty || koulutukset.contains(tunniste.koodiarvo))(
        KoskiErrorCategory.badRequest.validation.rakenne.tunnisteenKoodiarvoaEiLöydyRakenteesta(
          s"Tunnisteen koodiarvoa ${tunniste.koodiarvo} ei löytynyt opiskeluoikeuden voimassaoloaikana voimassaolleen rakenteen ${diaariNumero.get} mahdollisista koulutuksista. Tarkista tutkintokoodit ePerusteista."
        ))
  }

  private def validateDiaarinumero(diaarinumero: Option[String]): Either[HttpStatus, String] = {
    // Avoid sending totally bogus diaarinumeros to ePerusteet (e.g. 3000 characters long), as that leads
    // to "414 Request-URI Too Large" and eventually "Internal server error". Other than that, don't validate
    // the format (at least not yet), since in theory diaarinumero could contain spaces etc.
    diaarinumero match {
      case None => Left(KoskiErrorCategory.badRequest.validation.rakenne.diaariPuuttuu())
      case Some(d) if (d.length < 1) || (d.length > 30) => Left(KoskiErrorCategory.badRequest.validation.rakenne.tuntematonDiaari("Diaarinumeron muoto on virheellinen: " + diaarinumero.get.take(30)))
      case Some(d) => Right(d)
    }
  }

  private def validateOsaamisalatJaTutkintonimikkeet(
    rakenteet: List[TutkintoRakenne],
    osaamisalaKoodit: List[Koodistokoodiviite],
    tutkintonimikkeet: List[Koodistokoodiviite]
  ): HttpStatus = {
    HttpStatus.fold {
      val tuloksetOsaamisala = rakenteet.map { rakenne =>
        validateOsaamisalat(osaamisalaKoodit, rakenne)
      }
      val tuloksetTutkintonimike = rakenteet.map { rakenne =>
        validateTutkintonimikkeet(tutkintonimikkeet, rakenne)
      }
      if (tuloksetOsaamisala.exists(_.isOk) && tuloksetTutkintonimike.exists(_.isOk)) {
        List(HttpStatus.ok)
      }
      else {
        tuloksetOsaamisala ++ tuloksetTutkintonimike
      }
    }
  }

  private def validateOsaamisalat(osaamisalat: List[Koodistokoodiviite], rakenne: TutkintoRakenne): HttpStatus = {
    val tuntemattomatOsaamisalat: List[Koodistokoodiviite] = osaamisalat.filter(osaamisala => findOsaamisala(rakenne, osaamisala.koodiarvo).isEmpty)

    HttpStatus.fold(tuntemattomatOsaamisalat.map {
      osaamisala: Koodistokoodiviite => KoskiErrorCategory.badRequest.validation.rakenne.tuntematonOsaamisala(s"Osaamisala ${osaamisala.koodiarvo} ei löydy tutkintorakenteesta opiskeluoikeuden voimassaoloaikana voimassaolleelle perusteelle ${rakenne.diaarinumero} (${rakenne.id})")
    })
  }

  private def validateTutkintonimikkeet(tutkintonimikkeet: List[Koodistokoodiviite], rakenne: TutkintoRakenne): HttpStatus = {
    val tuntemattomatTutkintonimikkeet: List[Koodistokoodiviite] = tutkintonimikkeet.filter(tutkintonimike => findTutkintonimike(rakenne, tutkintonimike.koodiarvo).isEmpty)

    if (tuntemattomatTutkintonimikkeet.isEmpty) {
      HttpStatus.ok
    } else {
      val nimetJaKoodiarvot = tuntemattomatTutkintonimikkeet.map(tutkintonimike => s"${tutkintonimike.nimi.map(_.get("fi")).getOrElse("Tuntematon nimi")}(${tutkintonimike.koodiarvo})").mkString(",")

      HttpStatus.fold(tuntemattomatTutkintonimikkeet.map {
        tutkintonimike: Koodistokoodiviite =>
          KoskiErrorCategory.badRequest.validation.rakenne.tuntematonTutkintonimike(
            s"Tutkintonimikkeitä ${nimetJaKoodiarvot} ei löydy tutkintorakenteesta opiskeluoikeuden voimassaoloaikana voimassaolleelle perusteelle ${rakenne.diaarinumero} (${rakenne.id})"
          )
      })
    }
  }

  private def validateOsaamisala(osaamisala: Koodistokoodiviite, rakenteet: List[TutkintoRakenne]): HttpStatus = {
    HttpStatus.validate(rakenteet.exists(rakenne => findOsaamisala(rakenne, osaamisala.koodiarvo).nonEmpty))(
      KoskiErrorCategory.badRequest.validation.rakenne.tuntematonOsaamisala(s"Osaamisalaa ${osaamisala.nimi.map(_.get("fi")).getOrElse("")}(${osaamisala.koodiarvo}) ei löydy opiskeluoikeudelle määritellystä perusteesta.")
    )
  }

  private def validateTutkintonimike(tutkintonimike: Koodistokoodiviite, rakenteet: List[TutkintoRakenne]): HttpStatus = {
    HttpStatus.validate(rakenteet.exists(rakenne => findTutkintonimike(rakenne, tutkintonimike.koodiarvo).nonEmpty))(
      KoskiErrorCategory.badRequest.validation.rakenne.tuntematonTutkintonimike(s"Tutkintonimikettä ${tutkintonimike.nimi.map(_.get("fi")).getOrElse("")}(${tutkintonimike.koodiarvo}) ei löydy opiskeluoikeudelle määritellystä perusteesta.")
    )
  }

  private def validateTutkinnonOsanTutkinto(suoritus: MahdollisestiToiseenTutkintoonLiittyvä, vaadittuPerusteenVoimassaolopäivä: Option[LocalDate]) = {
    suoritus.tutkinto match {
      case Some(tutkinto) => HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(tutkinto, Some(ammatillisetKoulutustyypit), vaadittuPerusteenVoimassaolopäivä))
      case None => HttpStatus.ok
    }
  }

  private def validateTutkinnonOsanTutkinto(suoritus: ToiseenTutkintoonLiittyvä, vaadittuPerusteenVoimassaolopäivä: Option[LocalDate]) = {
    HttpStatus.justStatus(validateKoulutustyypitJaHaeRakenteet(suoritus.tutkinto, Some(ammatillisetKoulutustyypit), vaadittuPerusteenVoimassaolopäivä))
  }

  private def validateTutkinnonOsa(
    suoritus: MahdollisestiToiseenTutkintoonLiittyväTutkinnonOsanSuoritus,
    osa: ValtakunnallinenTutkinnonOsa,
    rakenne: TutkintoRakenne,
    suoritustapa: Koodistokoodiviite,
    alkamispäiväLäsnä: Option[LocalDate],
    vaadittuPerusteenVoimassaolopäivä: LocalDate,
    oo: KoskeenTallennettavaOpiskeluoikeus,
    ps: PäätasonSuoritus):
  HttpStatus = {
    val suoritustapaJaRakenne = rakenne.findSuoritustapaJaRakenne(suoritustapa)
      .orElse {
        // TOR-384 Siirtymäaikana (vuonna 2018 aloittaneet) käytetään suoritustapaa "reformi", vaikka
        // opiskelisi vanhojen perusteiden mukaisesti. Mikäli ePerusteista ei löydy tutkinnon rakennetta
        // suoritustavalla "reformi", tarkistetaan löytyykö rakenne suoritustavalla "naytto" tai "ops" ja
        // validoidaan sen mukaan.
        if (suoritustapa == Suoritustapa.reformi && alkamispäiväLäsnä.exists(_.getYear == 2018)) rakenne.koulutustyyppi match {
          case Koulutustyyppi.ammattitutkinto | Koulutustyyppi.erikoisammattitutkinto => rakenne.findSuoritustapaJaRakenne(Suoritustapa.naytto)
          case k if Koulutustyyppi.ammatillisenPerustutkinnonTyypit.contains(k) => rakenne.findSuoritustapaJaRakenne(Suoritustapa.ops)
          case _ => None
        } else None
      }
    suoritustapaJaRakenne match {
      case Some(suoritustapaJaRakenne) =>
        (suoritus.tutkinto, suoritus.tutkinnonOsanRyhmä) match {
          case (Some(tutkinto), _) if suoritus.tunnustettu.isDefined =>
            // Tunnustettu tutkinnon osa toisesta tutkinnosta.
            // Perusteen voimassaolon ajankohtaa ei ole rajoitettu, mutta validoidaan että rakenne löytyy diaarinumerolla
            validateTutkinnonOsanTutkinto(suoritus, None)
          case (Some(tutkinto), _) =>
            // Tutkinnon osa toisesta tutkinnosta.
            // Ei validoida rakenteeseen kuuluvuutta, vain se, että rakenne löytyy diaarinumerolla
            validateTutkinnonOsanTutkinto(suoritus, Some(vaadittuPerusteenVoimassaolopäivä))
          case (_, Some(Koodistokoodiviite(koodiarvo, _, _, _, _))) if List("3", "4").contains(koodiarvo) =>
            // Vapaavalintainen tai yksilöllisesti tutkintoa laajentava osa
            // Ei validoida rakenteeseen kuuluvuutta
            HttpStatus.ok
          case (_, _) =>
            // Validoidaan tutkintorakenteen mukaisesti
            findTutkinnonOsa(suoritustapaJaRakenne, osa.tunniste) match {
              case None =>
                KoskiErrorCategory.badRequest.validation.rakenne.tuntematonTutkinnonOsa(
                  s"Tutkinnon osa ${osa.tunniste} ei löydy tutkintorakenteesta opiskeluoikeuden voimassaoloaikana voimassaolleelle perusteelle ${rakenne.diaarinumero} (${rakenne.id}) - suoritustapa ${suoritustapaJaRakenne.suoritustapa.koodiarvo}")
              case Some(tutkinnonOsa) =>
                validateLaajuusJaOsaAlueet(suoritus, tutkinnonOsa, oo, ps, rakenne)
            }
        }
      case None =>
        KoskiErrorCategory.badRequest.validation.rakenne.suoritustapaaEiLöydyRakenteesta(s"Suoritustapaa ei löydy tutkinnon rakenteesta opiskeluoikeuden voimassaoloaikana voimassaolleelle perusteelle ${rakenne.diaarinumero} (${rakenne.id})")
    }
  }

  private def findTutkinnonOsa(rakenne: SuoritustapaJaRakenne, koulutusModuuliTunniste: Koodistokoodiviite): Option[TutkinnonOsa] = {
    rakenne.rakenne.flatMap(findTutkinnonOsa(_, koulutusModuuliTunniste))
  }

  private def findTutkinnonOsa(rakenne: RakenneOsa, koulutusModuuliTunniste: Koodistokoodiviite): Option[TutkinnonOsa] = rakenne match {
    case t: TutkinnonOsa if t.tunniste == koulutusModuuliTunniste => Some(t)
    case t: RakenneModuuli => t.osat.flatMap(findTutkinnonOsa(_, koulutusModuuliTunniste)).headOption
    case _ => None
  }

  private def findOsaamisala(rakenne: TutkintoRakenne, osaamisAlaKoodi: String) = rakenne.osaamisalat.find(_.koodiarvo == osaamisAlaKoodi)

  private def findTutkintonimike(rakenne: TutkintoRakenne, tutkintonimikeKoodi: String) = rakenne.tutkintonimikkeet.find(_.koodiarvo == tutkintonimikeKoodi)

  private def validateLaajuusJaOsaAlueet(suoritus: TutkinnonOsanSuoritus, perusteenTutkinnonOsa: TutkinnonOsa, oo: KoskeenTallennettavaOpiskeluoikeus, ps: PäätasonSuoritus, rakenne: TutkintoRakenne):
  HttpStatus = {
    val laajuusValidaatioPäällä = config.getBoolean("validaatiot.ammatillinenEPerusteOsaAlueLaajuusValidaatio")
    val koodiValidaatioAlkaa = LocalDate.parse(config.getString("validaatiot.ammatillinenEPerusteOsaAlueKoodiValidaatioAlkaa"))
    val koodiValidaatioPällä = LocalDate.now().isAfter(koodiValidaatioAlkaa.minusDays(1))
    val ytoOsaAlueLaajuusValidaatioAlkaa = LocalDate.parse(config.getString("validaatiot.ammatillinenEPerusteYtoOsaAlueLaajuusValidaatioAlkaa"))
    val ytoOsaAlueLaajuusValidaatioKoskee = suoritus.isInstanceOf[YhteisenTutkinnonOsanSuoritus] &&
      rakenne.voimassaoloAlkaa.exists(_.isEqualOrAfter(LocalDate.of(2026, 8, 1)))
    val ytoOsaAlueLaajuusValidaatioPäällä = ytoOsaAlueLaajuusValidaatioKoskee && !LocalDate.now().isBefore(ytoOsaAlueLaajuusValidaatioAlkaa)

    val logOnlyErrors = new ArrayBuffer[HttpStatus]()
    val ytoOsaAlueLogOnlyErrors = new ArrayBuffer[HttpStatus]()

    val osaStatus = perusteenTutkinnonOsa.laajuus match {
      case Some(perusteenLaajuus) if suoritus.arvioitu && suoritus.koulutusmoduuli.laajuus.exists(_.arvo < perusteenLaajuus) =>
        val laajuusError = KoskiErrorCategory.badRequest.validation.laajuudet.suorituksenLaajuusEiVastaaRakennetta(
          s"Arvioidun suorituksen '${suoritus.koulutusmoduuli.nimi.get("fi")}' laajuus oltava perusteen mukaan vähintään ${perusteenLaajuus}${suoritus.koulutusmoduuli.getLaajuus.map(l => s" (oli ${l.arvo})").getOrElse("")}"
        )
        if (laajuusValidaatioPäällä) {
          laajuusError
        } else {
          logOnlyErrors += laajuusError
          HttpStatus.ok
        }
      case _ => HttpStatus.ok
    }

    // Kielivalinnallisella osa-alueella on perusteessa kielikohtaiset laajuudet (esim. VVTK: ruotsi 1, suomi 2).
    def perusteenOsaAlue(osaAlueSuoritus: Suoritus): Option[TutkinnonOsanOsaAlue] = osaAlueSuoritus.koulutusmoduuli.tunniste match {
      case _: PaikallinenKoodi => None
      case tunniste =>
        val samaKoodi = perusteenTutkinnonOsa.osaAlueet.filter(_.koodiarvo == tunniste.koodiarvo)
        val samaKieli = osaAlueSuoritus.koulutusmoduuli match {
          case k: Kieliaine => samaKoodi.find(_.kieliKoodiarvo.exists(_.equalsIgnoreCase(k.kieli.koodiarvo)))
          case _ => None
        }
        samaKieli.orElse(samaKoodi.headOption)
    }

    val osaAlueStatuses = suoritus.osasuoritusLista.map(osaAlueSuoritus => perusteenOsaAlue(osaAlueSuoritus)
      .map(perusteOsaAlue => {
        val kieliStr = osaAlueSuoritus.koulutusmoduuli match {
          case k: Kieliaine => k.kieli.nimi.map(_.get("fi")).map(str => s", $str").getOrElse("")
          case _ => ""
        }
        val laajuusError = osaAlueSuoritus.koulutusmoduuli match {
          case mod: Valinnaisuus if osaAlueSuoritus.arvioitu => mod.pakollinen match {
            case true if perusteOsaAlue.pakollisenOsanLaajuus.isDefined && mod.getLaajuus.map(_.arvo) != perusteOsaAlue.pakollisenOsanLaajuus =>
              KoskiErrorCategory.badRequest.validation.laajuudet.suorituksenLaajuusEiVastaaRakennetta(
                s"Osa-alueen '${mod.nimi.get("fi")}${kieliStr}' (${osaAlueSuoritus.koulutusmoduuli.tunniste.koodiarvo}) pakollisen osan laajuus oltava perusteen mukaan ${perusteOsaAlue.pakollisenOsanLaajuus.get}${mod.getLaajuus.map(l => s" (oli ${l.arvo})").getOrElse("")}"
              )
            case false if perusteOsaAlue.valinnaisenOsanLaajuus.isDefined && mod.getLaajuus.map(_.arvo) != perusteOsaAlue.valinnaisenOsanLaajuus =>
              KoskiErrorCategory.badRequest.validation.laajuudet.suorituksenLaajuusEiVastaaRakennetta(
                s"Osa-alueen '${mod.nimi.get("fi")}${kieliStr}' (${osaAlueSuoritus.koulutusmoduuli.tunniste.koodiarvo}) valinnaisen osan laajuus oltava perusteen mukaan ${perusteOsaAlue.valinnaisenOsanLaajuus.get}${mod.getLaajuus.map(l => s" (oli ${l.arvo})").getOrElse("")}"
              )
            case _ => HttpStatus.ok
          }
          case _ => HttpStatus.ok
        }
        if (laajuusValidaatioPäällä || ytoOsaAlueLaajuusValidaatioPäällä) {
          laajuusError
        } else {
          (if (ytoOsaAlueLaajuusValidaatioKoskee) ytoOsaAlueLogOnlyErrors else logOnlyErrors) += laajuusError
          HttpStatus.ok
        }
      }).getOrElse(
        {
          val koodiError = osaAlueSuoritus.koulutusmoduuli.tunniste match {
            case _ if perusteenTutkinnonOsa.osaAlueet.isEmpty => HttpStatus.ok // Jos osa-alueita ei ole parsittu vanhan mallisesta perusteesta niin skipataan tämä validaatio.
            case t: Koodistokoodiviite if t.koodistoUri == "ammatillisenoppiaineet" && rakenne.voimassaoloAlkaa.exists(_.isEqualOrAfter(LocalDate.of(2022, 8, 1))) => KoskiErrorCategory.badRequest.validation.rakenne(s"Osa-alue '${osaAlueSuoritus.koulutusmoduuli.nimi.get("fi")}' (${osaAlueSuoritus.koulutusmoduuli.tunniste.koodiarvo}) ei kuulu perusteen mukaan tutkinnon osaan '${perusteenTutkinnonOsa.nimi.get("fi")}'")
            case _ => HttpStatus.ok // mm. paikalliset tutkinnon osat
          }
          if (koodiValidaatioPällä) {
            koodiError
          } else {
            logOnlyErrors += koodiError
            HttpStatus.ok
          }
        }
      ))

    def logitaVirheet(viesti: String, virheet: Iterable[HttpStatus]): Unit = virheet.foreach(error => {
      if (error.isError) {
        val diaari = ps.koulutusmoduuli match {
          case d: Diaarinumerollinen => d.perusteenDiaarinumero.getOrElse("")
          case _ => ""
        }
        logger.warn(s"$viesti: '${error.errorString.getOrElse("")}' " +
          s"opiskeluoikeus_oid: ${oo.oid.getOrElse("")} koulutustoimija_oid: ${oo.koulutustoimija.map(_.oid).getOrElse("")} oppilaitos_oid: ${oo.oppilaitos.map(_.oid).getOrElse("")} " +
          s"tutkinnon_diaarinumero: ${diaari} tutkinnon_nimi: '${ps.koulutusmoduuli.nimi.get("fi")}' tunnustettu: ${if (suoritus.tunnustettu.isDefined) "kyllä" else "ei"}"
        )
      }
    })

    logitaVirheet("Ammatillisen suoritusken E-peruste validaatio poissa päältä mutta epäonnistuisi virheillä", logOnlyErrors)
    logitaVirheet(s"Yhteisen tutkinnon osan osa-alueen laajuusvalidaatio alkaa $ytoOsaAlueLaajuusValidaatioAlkaa, epäonnistuisi virheillä", ytoOsaAlueLogOnlyErrors)

    HttpStatus.fold(List(osaStatus) ++ osaAlueStatuses)
  }

  private def validateLukio2019Diaarinumero(s: LukionPäätasonSuoritus2019) = {
    val diaarinumerorajaus = s.oppimäärä.koodiarvo match {
      case "aikuistenops" =>
        Perusteet.AikuistenLukiokoulutuksenOpetussuunnitelmanPerusteet2019
      case "nuortenops" =>
        Perusteet.LukionOpetussuunnitelmanPerusteet2019
      case _ =>
        Diaarinumerot(List())
    }
    val diaarinumero = s.koulutusmoduuli.perusteenDiaarinumero.getOrElse("")

    if (diaarinumerorajaus.matches(diaarinumero)) {
      HttpStatus.ok
    } else {
      KoskiErrorCategory.badRequest.validation.rakenne.vääräDiaari(s"""Väärä diaarinumero "$diaarinumero" suorituksella ${s.tyyppi.koodiarvo}, sallitut arvot: $diaarinumerorajaus""")
    }
  }

  private def validateLukio2015Diaarinumero(d: Diaarinumerollinen) = {
    val diaarinumero = d.perusteenDiaarinumero.getOrElse("")

    val lops2021Diaarinumerot = List(
      Perusteet.LukionOpetussuunnitelmanPerusteet2019.diaari,
      Perusteet.AikuistenLukiokoulutuksenOpetussuunnitelmanPerusteet2019.diaari
    )

    if (lops2021Diaarinumerot.contains(diaarinumero)) {
      KoskiErrorCategory.badRequest.validation.rakenne.vääräDiaari(s"Lukion aiemman opetusohjelman mukaisessa suorituksessa ei voi käyttää lukion 2019 opetussuunnitelman diaarinumeroa")
    } else {
      HttpStatus.ok
    }
  }

  def validateKoulutustyypinLöytyminenAmmatillisissa(oo: KoskeenTallennettavaOpiskeluoikeus): Either[HttpStatus, KoskeenTallennettavaOpiskeluoikeus] = {
    // Ammatillisille tutkinnoille varmistetaan että koulutustyyppi löytyi (halutaan erottaa
    // ammatilliset perustutkinnot, erityisammattitutkinnot, yms - muissa tapauksissa jo suorituksen tyyppi
    // on riittävä tarkkuus)
    koulutustyyppiTraversal.toIterable(oo).collectFirst { case k: AmmatillinenTutkintoKoulutus if k.koulutustyyppi.isEmpty => k } match {
      case Some(koulutus) if koulutus.perusteenDiaarinumero.isEmpty => Left(KoskiErrorCategory.badRequest.validation.rakenne.diaariPuuttuu())
      case Some(koulutus) if !koulutus.perusteenDiaarinumero.exists(onKoodistossa) => Left(KoskiErrorCategory.badRequest.validation.rakenne.tuntematonDiaari(s"Tutkinnon perustetta ei löydy diaarinumerolla ${koulutus.perusteenDiaarinumero.getOrElse("")}"))
      case Some(koulutus) => Left(KoskiErrorCategory.badRequest.validation.koodisto.koulutustyyppiPuuttuu(s"Koulutuksen ${koulutus.tunniste.koodiarvo} koulutustyyppiä ei löydy koulutustyyppi-koodistosta."))
      case None => Right(oo)
    }
  }

  def validateTaiteenPerusopetuksenPerusteenDiaarinumero2017(s: TaiteenPerusopetuksenPäätasonSuoritus): HttpStatus = {
    def validateDiaarinumero(s: TaiteenPerusopetuksenPäätasonSuoritus, expected: String): HttpStatus = {
      HttpStatus.validate(s.koulutusmoduuli.perusteenDiaarinumero.contains(expected)) {
        KoskiErrorCategory.badRequest.validation.rakenne.vääräDiaari(s"""Väärä diaarinumero "${s.koulutusmoduuli.perusteenDiaarinumero.getOrElse("")}" suorituksella ${s.tyyppi.koodiarvo}, sallitut arvot: $expected""")
      }
    }

    s match {
      case s: TaiteenPerusopetuksenPäätasonSuoritus if s.koulutusmoduuli.perusteenDiaarinumero.exists(onKoodistossa) => HttpStatus.ok
      case s: TaiteenPerusopetuksenYleisenOppimääränYhteistenOpintojenSuoritus =>
        validateDiaarinumero(s, Perusteet.TaiteenPerusopetuksenYleisenOppimääränPerusteet2017.diaari)
      case s: TaiteenPerusopetuksenYleisenOppimääränTeemaopintojenSuoritus =>
        validateDiaarinumero(s, Perusteet.TaiteenPerusopetuksenYleisenOppimääränPerusteet2017.diaari)
      case s: TaiteenPerusopetuksenLaajanOppimääränPerusopintojenSuoritus =>
        validateDiaarinumero(s, Perusteet.TaiteenPerusopetuksenLaajanOppimääränPerusteet2017.diaari)
      case s: TaiteenPerusopetuksenLaajanOppimääränSyventävienOpintojenSuoritus =>
        validateDiaarinumero(s, Perusteet.TaiteenPerusopetuksenLaajanOppimääränPerusteet2017.diaari)
    }
  }
}
