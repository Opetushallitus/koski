package fi.oph.koski.validation

import com.typesafe.config.Config
import fi.oph.koski.henkilo.LaajatOppijaHenkilöTiedot
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log.Logging
import fi.oph.koski.opiskeluoikeus.CompositeOpiskeluoikeusRepository
import fi.oph.koski.schema._
import fi.oph.koski.validation.PerusopetuksenOpiskeluoikeusValidation.sisältääNuortenPerusopetuksenOppimääränTaiVuosiluokanSuorituksen

import scala.collection.mutable
import scala.jdk.CollectionConverters._

object DuplikaattiValidation extends Logging {

  def samaOo(oo1: Opiskeluoikeus, oo2: Opiskeluoikeus): Boolean = {
    val samaOid = oo2.oid.isDefined && oo2.oid == oo1.oid
    val samaLähdejärjestelmänId = oo2.lähdejärjestelmänId.isDefined && oo2.lähdejärjestelmänId == oo1.lähdejärjestelmänId
    samaOid || samaLähdejärjestelmänId
  }

  def validateDuplikaatit(
    opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus,
    oppijanHenkilötiedot: LaajatOppijaHenkilöTiedot,
    opiskeluoikeusRepository: CompositeOpiskeluoikeusRepository,
    config: Config
  ): HttpStatus = {
    lazy val isMuuAmmatillinenOpiskeluoikeus: Boolean =
      opiskeluoikeus.suoritukset.forall {
        case _: MuunAmmatillisenKoulutuksenSuoritus => true
        case _ => false
      }

    lazy val isAmmatillisenTutkinnonOsittainenTaiKokoTutkintoKoulutuksenSuoritus: Boolean =
      opiskeluoikeus.suoritukset.exists {
        case _: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus => true
        case _: NäyttötutkintoonValmistavanKoulutuksenSuoritus => true
        case _ => false
      }

    lazy val isAmmatillisenTutkinnonOsaaPienemmistäKokonaisuuksistaKoostuvaKoulutus: Boolean =
      opiskeluoikeus.suoritukset.forall {
        case _: TutkinnonOsaaPienemmistäKokonaisuuksistaKoostuvaSuoritus => true
        case _ => false
      }

    lazy val isLukionOppimäärä: Boolean = opiskeluoikeus.suoritukset.forall {
      case _: LukionOppimääränSuoritus2015 | _: LukionOppimääränSuoritus2019 => true
      case _ => false
    }

    lazy val isJotpa: Boolean =
      opiskeluoikeus.suoritukset.forall {
        case _: VapaanSivistystyönJotpaKoulutuksenSuoritus => true
        case _ => false
      }

    lazy val isVstVapaatavoitteinen: Boolean =
      opiskeluoikeus.suoritukset.forall {
        case _: VapaanSivistystyönVapaatavoitteisenKoulutuksenSuoritus => true
        case _ => false
      }

    lazy val oppijanOpiskeluoikeudet = opiskeluoikeusRepository.findByOppija(
        tunnisteet = oppijanHenkilötiedot,
        useVirta = false,
        useYtr = false
      )(KoskiSpecificSession.systemUser)
      .warningsToLeft

    lazy val oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi = oppijanOpiskeluoikeudet
      .map(_
        .filterNot(samaOo(opiskeluoikeus, _))
        .filterNot(oo =>
          oo.sisältyyOpiskeluoikeuteen.isDefined != opiskeluoikeus.sisältyyOpiskeluoikeuteen.isDefined
        )
        .filter(_.oppilaitos.map(_.oid) == opiskeluoikeus.oppilaitos.map(_.oid))
        .filter(_.tyyppi == opiskeluoikeus.tyyppi)
        .filter(_.suoritukset.headOption.map(_.koulutusmoduuli.tunniste.koodiarvo) == opiskeluoikeus.suoritukset.headOption.map(_.koulutusmoduuli.tunniste.koodiarvo))
        .filter(_.suoritukset.headOption.map(_.tyyppi.koodiarvo) == opiskeluoikeus.suoritukset.headOption.map(_.tyyppi.koodiarvo))
      )

    lazy val aiemminTallennettuOpiskeluoikeus = oppijanOpiskeluoikeudet.map(_.find(samaOo(opiskeluoikeus, _)))

    def samaDiaarinumeroAmmatillinen(muuOpiskeluoikeus: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus): Boolean = {
      val duplikaatinSallivatAmmatillisenKoulutuksenPerusteenDiaarinumerot: mutable.Buffer[String] =
        config.getStringList("validaatiot.duplikaatinSallivatAmmatillisenKoulutuksenPerusteenDiaarinumerot").asScala

      def diaarinumerot(oo: Opiskeluoikeus): List[String] = oo.suoritukset
        .collect { case s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus => s }
        .flatMap(s => s.koulutusmoduuli.perusteenDiaarinumero)

      opiskeluoikeus match {
        case oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus if diaarinumerot(oo).intersect(duplikaatinSallivatAmmatillisenKoulutuksenPerusteenDiaarinumerot).nonEmpty => false
        case oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus => diaarinumerot(oo).intersect(diaarinumerot(muuOpiskeluoikeus)).nonEmpty
        case _ => false
      }
    }

    def päällekkäinenAikajakso(oo: Opiskeluoikeus): Boolean = {
      Aikajakso(opiskeluoikeus.alkamispäivä, opiskeluoikeus.päättymispäivä)
        .overlaps(Aikajakso(oo.alkamispäivä, oo.päättymispäivä))
    }

    def findPäällekkäinenAikajakso(vertailtavatOot: Seq[Opiskeluoikeus]): Option[Opiskeluoikeus] = {
      vertailtavatOot.find(päällekkäinenAikajakso)
    }

    def samaTutkintopäivä(oo: KielitutkinnonOpiskeluoikeus): Boolean = {
      oo.alkamispäivä == opiskeluoikeus.alkamispäivä
    }

    def findSamaOppilaitosJaTyyppiSamaanAikaan(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi.map(findPäällekkäinenAikajakso)
    }

    def findConflictingPerusopetus(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      if (sisältääNuortenPerusopetuksenOppimääränTaiVuosiluokanSuorituksen(opiskeluoikeus)) {
        val vertailtavatOot = oppijanOpiskeluoikeudet
          .map(_
            .filterNot(samaOo(opiskeluoikeus, _))
            .filterNot(oo => oo.sisältyyOpiskeluoikeuteen.isDefined != opiskeluoikeus
              .sisältyyOpiskeluoikeuteen
              .isDefined
            )
            .filter(_.oppilaitos.map(_.oid) == opiskeluoikeus.oppilaitos.map(_.oid))
            .filter(_.tyyppi == opiskeluoikeus.tyyppi)
            .filter(sisältääNuortenPerusopetuksenOppimääränTaiVuosiluokanSuorituksen)
          )
        // Oppimäärän opinnot, vain aikajaksoltaan kokonaan erillisiä saa duplikoida
        vertailtavatOot.map(findPäällekkäinenAikajakso)
      } else {
        val vertailtavatOot = oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi
          .map(_.filterNot(sisältääNuortenPerusopetuksenOppimääränTaiVuosiluokanSuorituksen))
        // aineopinnot, vain päättyneitä saa duplikoida
        vertailtavatOot.map(_.find(_.päättymispäivä.isEmpty))
      }
    }

    def findConflictingAmmatillinen(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      // Sama diaarinumero ammatillisen tutkinnon osittaisilla tai koko suorituksilla ja päällekkäinen aikajakso
      // tai päällekkäinen aikajakso muissa tapauksissa
      oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi.map(_.find {
        case a: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus if isAmmatillisenTutkinnonOsittainenTaiKokoTutkintoKoulutuksenSuoritus =>
          samaDiaarinumeroAmmatillinen(a) && päällekkäinenAikajakso(a)
        case _: AmmatillinenOpiskeluoikeus if isAmmatillisenTutkinnonOsaaPienemmistäKokonaisuuksistaKoostuvaKoulutus => false
        case a: AmmatillinenOpiskeluoikeus => päällekkäinenAikajakso(a)
        case _ => false
      })
    }

    def opintokokonaisuus(oo: Opiskeluoikeus): Option[Koodistokoodiviite] = oo.suoritukset.collectFirst {
      case v: VapaanSivistystyönVapaatavoitteisenKoulutuksenSuoritus => v.koulutusmoduuli.opintokokonaisuus
      case v: VapaanSivistystyönJotpaKoulutuksenSuoritus => Some(v.koulutusmoduuli.opintokokonaisuus)
      case v: MuunKuinSäännellynKoulutuksenPäätasonSuoritus => Some(v.koulutusmoduuli.opintokokonaisuus)
    }.flatten

    def kielitutkinnonTasoJaKieli(oo: Opiskeluoikeus): Option[(String, String)] = oo.suoritukset.collectFirst {
      case v: YleisenKielitutkinnonSuoritus => (v.koulutusmoduuli.tunniste.koodiarvo, v.koulutusmoduuli.kieli.koodiarvo)
      case v: ValtionhallinnonKielitutkinnonSuoritus => (v.koulutusmoduuli.tunniste.koodiarvo, v.koulutusmoduuli.kieli.koodiarvo)
    }

    def findConflictingVstOpintokokonaisuudella(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi.map(_.find {
        case muuOo: VapaanSivistystyönOpiskeluoikeus =>
          opintokokonaisuus(opiskeluoikeus)
            .exists(ok => opintokokonaisuus(muuOo).exists(muuOk => ok.equals(muuOk))) && päällekkäinenAikajakso(muuOo)
        case _ => false
      })
    }

    def findConflictingMuks(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi.map(_.find {
        case muuOo: MuunKuinSäännellynKoulutuksenOpiskeluoikeus =>
          opintokokonaisuus(opiskeluoikeus)
            .exists(ok => opintokokonaisuus(muuOo).exists(muuOk => ok.equals(muuOk))) && päällekkäinenAikajakso(muuOo)
        case _ => false
      })
    }

    def findNuortenPerusopetuksessaUseitaKeskeneräisiäVuosiluokanSuorituksia(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      def getLuokkaAste(s: Suoritus) = s.koulutusmoduuli.tunniste.koodiarvo

      def getVuosiluokat(oo: Opiskeluoikeus) = oo.suoritukset.collect { case s: PerusopetuksenVuosiluokanSuoritus => s }

      def getSuoritetutLuokkaAsteet(oo: Opiskeluoikeus): List[String] = getVuosiluokat(oo).filterNot(_.kesken).map(getLuokkaAste)

      def getKeskeneräisetLuokkaAsteet(oo: Opiskeluoikeus): List[String] = getVuosiluokat(oo).filter(_.kesken).map(getLuokkaAste)

      aiemminTallennettuOpiskeluoikeus match {
        case Right(Some(aiempi)) if aiempi.oid == opiskeluoikeus.oid =>
          val aiemminTallennetutKeskeneräisetLuokkaAsteet = getKeskeneräisetLuokkaAsteet(aiempi)
          val uudetkeskeneräisetLuokkaAsteet = getKeskeneräisetLuokkaAsteet(opiskeluoikeus)
          val suoritetutLuokkaAsteet = getSuoritetutLuokkaAsteet(opiskeluoikeus)

          val keskentilaisetVuosiluokanSuoritukset =
            (aiemminTallennetutKeskeneräisetLuokkaAsteet.diff(suoritetutLuokkaAsteet) ++ uudetkeskeneräisetLuokkaAsteet).distinct

          if (keskentilaisetVuosiluokanSuoritukset.size > 1) {
            val luokat = keskentilaisetVuosiluokanSuoritukset.mkString(" ja ")
            val message = s"Nuorten perusopetuksen opiskeluoikeudessa ei saa olla kuin enintään yksi kesken-tilainen vuosiluokan suoritus. Siirron jälkeen kesken olisivat perusopetuksen luokka-asteet $luokat."
            Left(KoskiErrorCategory.badRequest.validation.tila.useitaKeskeneräisiäVuosiluokanSuoritukia(message))
          } else {
            Right(None)
          }
        case _ => Right(None)
      }
    }

    def findConflictingKielitutkinto(): Either[HttpStatus, Option[Opiskeluoikeus]] = {
      oppijanMuutOpiskeluoikeudetSamaOppilaitosJaTyyppi.map(_.find {
        case muuOo: KielitutkinnonOpiskeluoikeus =>
          kielitutkinnonTasoJaKieli(opiskeluoikeus)
            .exists(ok => kielitutkinnonTasoJaKieli(muuOo).exists(muuOk => ok.equals(muuOk))) &&
            samaTestinJärjestäjä(muuOo) &&
            (if (muuOo.isValtionhallinnonKielitutkinto) {
              päällekkäinenAikajakso(muuOo)
            } else {
              samaTutkintopäivä(muuOo)
            })
        case _ => false
      })
    }

    def samaTestinJärjestäjä(oo: KielitutkinnonOpiskeluoikeus): Boolean = {
      val a = testinJärjestäjä(oo)
      val b = testinJärjestäjä(opiskeluoikeus)
      a.isDefined && b.isDefined && a.map(_.oid) == b.map(_.oid)
    }

    def testinJärjestäjä(oo: Opiskeluoikeus): Option[OrganisaatioWithOid] =
      oo.suoritukset.headOption.flatMap {
        case s: YleisenKielitutkinnonSuoritus => Some(s.järjestäjä)
        case _ => None
      }

    def throwIfConflictingExists(
      isConflicting: () => Either[HttpStatus, Option[Opiskeluoikeus]]
    ): HttpStatus = {
      isConflicting() match {
        case Right(Some(_)) =>
          KoskiErrorCategory.conflict.exists()
        case Right(None) => HttpStatus.ok
        case Left(error) => error
      }
    }

    opiskeluoikeus match {
      case _: EsiopetuksenOpiskeluoikeus => throwIfConflictingExists(findSamaOppilaitosJaTyyppiSamaanAikaan)
      case _: PerusopetukseenValmistavanOpetuksenOpiskeluoikeus => throwIfConflictingExists(findSamaOppilaitosJaTyyppiSamaanAikaan)
      case _: AikuistenPerusopetuksenOpiskeluoikeus => throwIfConflictingExists(findSamaOppilaitosJaTyyppiSamaanAikaan)
      case _: PerusopetuksenOpiskeluoikeus =>
        HttpStatus.fold(
          throwIfConflictingExists(findConflictingPerusopetus),
          throwIfConflictingExists(findNuortenPerusopetuksessaUseitaKeskeneräisiäVuosiluokanSuorituksia),
        )
      case _: AmmatillinenOpiskeluoikeus if isMuuAmmatillinenOpiskeluoikeus => HttpStatus.ok
      case _: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus => throwIfConflictingExists(findConflictingAmmatillinen)
      case _: LukionOpiskeluoikeus if !isLukionOppimäärä => HttpStatus.ok
      case _: LukionOpiskeluoikeus if isLukionOppimäärä => throwIfConflictingExists(findSamaOppilaitosJaTyyppiSamaanAikaan)
      case _: VapaanSivistystyönOpiskeluoikeus if isJotpa || isVstVapaatavoitteinen => throwIfConflictingExists(findConflictingVstOpintokokonaisuudella)
      case _: VapaanSivistystyönOpiskeluoikeus => throwIfConflictingExists(findSamaOppilaitosJaTyyppiSamaanAikaan)
      case _: MuunKuinSäännellynKoulutuksenOpiskeluoikeus => throwIfConflictingExists(findConflictingMuks)
      case _: TaiteenPerusopetuksenOpiskeluoikeus => HttpStatus.ok
      case _: KielitutkinnonOpiskeluoikeus => throwIfConflictingExists(findConflictingKielitutkinto)
      case _: Opiskeluoikeus => throwIfConflictingExists(findSamaOppilaitosJaTyyppiSamaanAikaan)
    }
  }

}
