package fi.oph.koski.eperusteetvalidation

import fi.oph.koski.eperusteet.EPerusteetRepository
import fi.oph.koski.koodisto.KoodistoViitePalvelu
import fi.oph.koski.log.Logging
import fi.oph.koski.schema._
import fi.oph.koski.tutkinto.Koulutustyyppi.{ammatillinenPerustutkintoErityisopetuksena, valmaErityisopetuksena}
import fi.oph.koski.tutkinto.TutkintoRepository
import mojave._

import java.time.LocalDate

class EPerusteetFiller(
  ePerusteet: EPerusteetRepository,
  tutkintoRepository: TutkintoRepository,
  koodistoViitePalvelu: KoodistoViitePalvelu
) extends EPerusteetValidationUtils(tutkintoRepository, koodistoViitePalvelu) with Logging {

  def addKoulutustyyppi(oo: KoskeenTallennettavaOpiskeluoikeus): KoskeenTallennettavaOpiskeluoikeus = {
    koulutustyyppiTraversal.modify(oo) { koulutus =>
      val koulutustyyppi = koulutus match {
        case d: Diaarinumerollinen if !d.perusteenDiaarinumero.exists(onKoodistossa) =>
          d.perusteenDiaarinumero.flatMap(haeKoulutustyyppi)
        case _ =>
          val koulutustyyppiKoodisto = koodistoViitePalvelu.koodistoPalvelu.getLatestVersionRequired("koulutustyyppi")
          val koulutusTyypit = koodistoViitePalvelu.getSisältyvätKoodiViitteet(koulutustyyppiKoodisto, koulutus.tunniste).toList.flatten
          koulutusTyypit.filterNot(koodi => List(ammatillinenPerustutkintoErityisopetuksena.koodiarvo, valmaErityisopetuksena.koodiarvo).contains(koodi.koodiarvo)).headOption
      }
      lens[PääteltävänKoulutustyypinSisältäväKoulutusmoduuli].field[Option[Koodistokoodiviite]]("koulutustyyppi").set(koulutus)(koulutustyyppi)
    }
  }

  def fillPerusteenNimi(oo: KoskeenTallennettavaOpiskeluoikeus): KoskeenTallennettavaOpiskeluoikeus = {
    val päivä = oo.getVaadittuPerusteenVoimassaolopäivä
    oo match {
      case a: AmmatillinenOpiskeluoikeus => a.withSuoritukset(
        a.suoritukset.map {
          case s: AmmatillisenTutkinnonSuoritus =>
            fillTutkinnonOsienPerusteidenNimet(s.copy(koulutusmoduuli = perusteenNimellä(s.koulutusmoduuli, päivä)), päivä)
          case s: NäyttötutkintoonValmistavanKoulutuksenSuoritus =>
            s.copy(tutkinto = perusteenNimellä(s.tutkinto, päivä))
          case s: AmmatillisenTutkinnonOsittainenSuoritus =>
            fillTutkinnonOsienPerusteidenNimet(s.copy(koulutusmoduuli = perusteenNimellä(s.koulutusmoduuli, päivä)), päivä)
          case s: AmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus =>
            fillTutkinnonOsienPerusteidenNimet(s, päivä)
          case s: TutkinnonOsaaPienemmistäKokonaisuuksistaKoostuvaSuoritus =>
            fillPienempienKokonaisuuksienPerusteidenNimet(s, päivä)
          case s: MuunAmmatillisenKoulutuksenSuoritus =>
            fillPienempienKokonaisuuksienPerusteidenNimet(s, päivä)
          case o => o
        })
      case a: AhvenanmaanAmmatillinenOpiskeluoikeus => a.withSuoritukset(
        a.suoritukset.map {
          case s: AhvenanmaanAmmatillisenTutkinnonSuoritus =>
            fillTutkinnonOsienPerusteidenNimet(s.copy(koulutusmoduuli = perusteenNimellä(s.koulutusmoduuli, päivä)), päivä)
          case s: AhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus =>
            fillTutkinnonOsienPerusteidenNimet(s.copy(koulutusmoduuli = perusteenNimellä(s.koulutusmoduuli, päivä)), päivä)
        })
      case x => x
    }
  }

  // Vaihtaa vain linkitettyjen tutkinnon osien perusteiden nimet, ja vain jos näytettävä nimi muuttuisi
  def korjaaLinkitettyjenPerusteidenNimet(
    oo: KoskeenTallennettavaOpiskeluoikeus,
    korjattava: AmmatillinenTutkintoKoulutus => Boolean
  ): KoskeenTallennettavaOpiskeluoikeus = {
    val päivä = oo.getVaadittuPerusteenVoimassaolopäivä

    def korjaa(tutkinto: AmmatillinenTutkintoKoulutus): AmmatillinenTutkintoKoulutus =
      Some(tutkinto)
        .filter(korjattava)
        .map(linkitetynPerusteenNimellä(_, päivä))
        .filter(korjattu => korjattu.perusteenNimi.isDefined && näytettäväNimi(korjattu) != näytettäväNimi(tutkinto))
        .getOrElse(tutkinto)

    oo match {
      case a: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus =>
        a.withSuoritukset(a.suoritukset.map(mapLinkitetytTutkinnot(_)(korjaa)))
      case x => x
    }
  }

  private def näytettäväNimi(tutkinto: AmmatillinenTutkintoKoulutus): Option[String] =
    tutkinto.perusteenNimi.orElse(tutkinto.tunniste.nimi).map(_.get("fi"))

  private def fillTutkinnonOsienPerusteidenNimet(suoritus: PäätasonSuoritus, päivä: LocalDate): PäätasonSuoritus =
    mapLinkitetytTutkinnot(suoritus)(linkitetynPerusteenNimellä(_, päivä))

  private def mapLinkitetytTutkinnot(suoritus: PäätasonSuoritus)(f: AmmatillinenTutkintoKoulutus => AmmatillinenTutkintoKoulutus): PäätasonSuoritus =
    suoritus.withOsasuoritukset(suoritus.osasuoritukset.map(_.map {
      case os: YhteisenAmmatillisenTutkinnonOsanSuoritus => os.copy(tutkinto = os.tutkinto.map(f))
      case os: MuunAmmatillisenTutkinnonOsanSuoritus => os.copy(tutkinto = os.tutkinto.map(f))
      case os: YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.copy(tutkinto = os.tutkinto.map(f))
      case os: MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.copy(tutkinto = os.tutkinto.map(f))
      case os: YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanUseastaTutkinnostaSuoritus => os.copy(tutkinto = f(os.tutkinto))
      case os: MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanUseastaTutkinnostaSuoritus => os.copy(tutkinto = f(os.tutkinto))
      case os => os
    }))

  private def fillPienempienKokonaisuuksienPerusteidenNimet(suoritus: PäätasonSuoritus, päivä: LocalDate): PäätasonSuoritus =
    suoritus.withOsasuoritukset(suoritus.osasuoritukset.map(_.map {
      case os: PaikalliseenTutkinnonOsaanLiittyvänTutkinnonOsaaPienemmänKokonaisuudenSuoritus =>
        os.copy(liittyyTutkintoon = perusteenNimellä(os.liittyyTutkintoon, päivä))
      case os => os
    }))

  private def perusteenNimellä(tutkinto: AmmatillinenTutkintoKoulutus, päivä: LocalDate): AmmatillinenTutkintoKoulutus =
    tutkinto.copy(perusteenNimi = tutkinto.perusteenDiaarinumero.flatMap(perusteenNimi(_, Some(päivä))))

  // Linkitetyn tutkinnon peruste on voinut vanhentua ennen opiskeluoikeutta, esim. kun osa on tunnustettu
  private def linkitetynPerusteenNimellä(tutkinto: AmmatillinenTutkintoKoulutus, päivä: LocalDate): AmmatillinenTutkintoKoulutus =
    tutkinto.copy(perusteenNimi = tutkinto.perusteenDiaarinumero.flatMap(diaarinumero =>
      perusteenNimi(diaarinumero, Some(päivä)).orElse(perusteenNimi(diaarinumero, None))
    ))

  private def perusteenNimi(diaariNumero: String, päivä: Option[LocalDate]): Option[LocalizedString] = {
    ePerusteet.findPerusteenYksilöintitiedot(diaariNumero, päivä)
      .headOption
      .map(_.nimi)
      .flatMap(LocalizedString.sanitize)
  }

  def fillTutkinnonOsanRyhmät(opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus): KoskeenTallennettavaOpiskeluoikeus = opiskeluoikeus match {
    case oo: AmmatillinenOpiskeluoikeus => oo.withSuoritukset(
      oo.suoritukset.map {
        case s: AmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus => s.withOsasuoritukset(
          s.osasuoritukset.map(oss => oss.map {
            case os: YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanUseastaTutkinnostaSuoritus if os.tutkinnonOsanRyhmä.isEmpty =>
              os.copy(tutkinnonOsanRyhmä = yhteinenTutkinnonOsanRyhmä)
            case os => os
          })
        )
        case s => s
      }
    )
    case oo => oo
  }
}
