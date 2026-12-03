package fi.oph.koski.validation

import com.typesafe.config.Config
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.opiskeluoikeus.KoskiOpiskeluoikeusRepository
import fi.oph.koski.schema._
import fi.oph.koski.tutkinto.Koulutustyyppi

import java.time.LocalDate
import scala.annotation.tailrec

object AmmatillinenValidation {
  def validateAmmatillinenOpiskeluoikeus(config: Config)(
    opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus,
    henkilö: Option[Henkilö],
    koskiOpiskeluoikeudet: KoskiOpiskeluoikeusRepository
  )(implicit user: KoskiSpecificSession): HttpStatus = {
    opiskeluoikeus match {
      case ammatillinen: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus =>
        lazy val isKuoriopiskeluoikeus = koskiOpiskeluoikeudet.isKuoriOpiskeluoikeus(ammatillinen)
        // Korotusta ja VOS-uudistusta koskevia sääntöjä ei sovelleta Ahvenanmaan ammatilliseen koulutukseen.
        def vainMannerSuomessa(validate: AmmatillinenOpiskeluoikeus => HttpStatus): HttpStatus = ammatillinen match {
          case mannerSuomen: AmmatillinenOpiskeluoikeus => validate(mannerSuomen)
          case _ => HttpStatus.ok
        }
        HttpStatus.fold(
          validateUseaPäätasonSuoritus(ammatillinen),
          validateKeskeneräiselläSuorituksellaEiSaaOllaKeskiarvoa(ammatillinen),
          validateKeskiarvoOlemassaJosSuoritusOnValmis(ammatillinen, isKuoriopiskeluoikeus),
          vainMannerSuomessa(validateAmmatillisenKorotus),
          vainMannerSuomessa(validateKorotuksenAlkuperäinenOpiskeluoikeus(_, henkilö, koskiOpiskeluoikeudet)),
          validateOpiskeluoikeudenArvionnit(ammatillinen),
          validateTutkinnonUusiinPerusteisiinSiirtyminen(ammatillinen),
          vainMannerSuomessa(validatePaikallinenMuuAmmatillinenKoulutusRajapäivänJälkeen(config, _)),
          vainMannerSuomessa(validateAikajaksotJaTilatVosUudistuksenRajapäivänJälkeen(config, _)),
          vainMannerSuomessa(validateHenkilöstökoulutusVosUudistuksenRajapäivänJälkeen(config, _)),
          validateViestintäJaVuorovaikutusOsaAlueetEiValtakunnallisina(ammatillinen),
          validateViestintäJaVuorovaikutus26KoodiarvotEiSallittuEnnen2026(ammatillinen, config),
          validateOsatutkintotavoitteisenValmistuminen(ammatillinen, isKuoriopiskeluoikeus),
          validateNäyttöjenSuoritusajat(ammatillinen),
          validateYhteistenTutkinnonOsienLaajuus(ammatillinen, isKuoriopiskeluoikeus)
        )
      case _ => HttpStatus.ok
    }
  }

  private def validateKeskeneräiselläSuorituksellaEiSaaOllaKeskiarvoa(ammatillinen: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus) = {
    def katsotaanEronneeksi(a: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus) = a.tila.opiskeluoikeusjaksot.last.tila.koodiarvo == "katsotaaneronneeksi"
    def tutkinnonOsaOlemassa(a: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus) = if (a.osasuoritukset.isDefined) a.osasuoritukset.get.exists(os => os.valmis) else false

    val keskiarvotVainKunSallittu = ammatillinen.suoritukset.forall {
      case s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus =>
        if (s.keskiarvo.isDefined) s.valmis || (katsotaanEronneeksi(ammatillinen) && tutkinnonOsaOlemassa(s)) else true
      case _ => true
    }

    if (keskiarvotVainKunSallittu) HttpStatus.ok else KoskiErrorCategory.badRequest.validation.ammatillinen.keskiarvoaEiSallitaKeskeneräiselleSuoritukselle()
  }

  private def validateKeskiarvoOlemassaJosSuoritusOnValmis(ammatillinen: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus, isKuoriopiskeluoikeus: Boolean) = {
    val keskiarvotOlemassa = ammatillinen.suoritukset.forall {
      case s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus =>
        if (keskiarvoPakollinenVahvistuspäivänä(s, isKuoriopiskeluoikeus)) s.keskiarvo.isDefined else true
      case _ => true
    }
    if (keskiarvotOlemassa) HttpStatus.ok else KoskiErrorCategory.badRequest.validation.ammatillinen.valmiillaSuorituksellaPitääOllaKeskiarvo()
  }

  private def keskiarvoPakollinenVahvistuspäivänä(s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus, isKuoriopiskeluoikeus: Boolean) = {
    def valmistunutReforminTaiOpsinMukaan(a: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus) = {
      a.koulutusmoduuli.koulutustyyppi.contains(Koulutustyyppi.ammatillinenPerustutkinto) &&
        List("ops", "reformi").contains(a.suoritustapa.koodiarvo)
    }

    def valmisJaVahvistettuAikaisintaan(a: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenTaiKokoSuoritus, earliestDate: LocalDate): Boolean =
      a.valmis && a.vahvistus.exists(it => it.päivä.isAfter(earliestDate) || it.päivä.isEqual(earliestDate))

    val keskiarvoPakollinenAlkaen = s match {
      case _: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonSuoritus => LocalDate.of(2018, 1, 15)
      case _: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus => LocalDate.of(2022, 1, 1)
    }

    valmistunutReforminTaiOpsinMukaan(s) &&
      valmisJaVahvistettuAikaisintaan(s, keskiarvoPakollinenAlkaen) &&
      !isKuoriopiskeluoikeus
  }

  private def validateUseaPäätasonSuoritus(opiskeluoikeus: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus): HttpStatus = {
    opiskeluoikeus.suoritukset.length match {
      case 1 => HttpStatus.ok
      case 2 if näyttötutkintoJaNäyttöönValmistavaLöytyvät(opiskeluoikeus) => HttpStatus.ok
      case _ => KoskiErrorCategory.badRequest.validation.ammatillinen.useampiPäätasonSuoritus()
    }
  }

  private def näyttötutkintoJaNäyttöönValmistavaLöytyvät(opiskeluoikeus: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus) = {
    opiskeluoikeus.suoritukset.exists {
      case tutkintoSuoritus: AmmatillisenTutkinnonOsittainenSuoritus if tutkintoSuoritus.korotettuOpiskeluoikeusOid.isDefined => false
      case tutkintoSuoritus: AmmatillisenTutkinnonOsittainenTaiKokoSuoritus if tutkintoSuoritus.suoritustapa.koodiarvo == "naytto" => true
      case _ => false
    } && opiskeluoikeus.suoritukset.exists {
      case _: NäyttötutkintoonValmistavanKoulutuksenSuoritus => true
      case _ => false
    }
  }

  private def validateYhteistenTutkinnonOsienLaajuus(
    ammatillinen: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus,
    isKuoriopiskeluoikeus: Boolean
  ): HttpStatus = {
    HttpStatus.fold(ammatillinen.suoritukset.map {
      case s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonSuoritus
        if !isKuoriopiskeluoikeus
        && s.koulutusmoduuli.koulutustyyppi.contains(Koulutustyyppi.ammatillinenPerustutkinto) =>
        validateTäydenTutkinnonYhteistenOsienLaajuus(s)
      case s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus if !onKorotus(s) =>
        validateOsittaisenYhteisenTutkinnonOsanLaajuus(s.osasuoritusLista)
      case s: AmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus =>
        validateOsittaisenYhteisenTutkinnonOsanLaajuus(s.osasuoritusLista)
      case _ => HttpStatus.ok
    })
  }

  private def validateTäydenTutkinnonYhteistenOsienLaajuus(s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonSuoritus): HttpStatus = {
    val yhteisetOsaSuoritukset = s.osasuoritusLista.filter(o => o.arvioitu && AmmatillisenTutkinnonOsa.yhteisetTutkinnonOsat.contains(o.koulutusmoduuli.tunniste))

    HttpStatus.fold(yhteisetOsaSuoritukset.map { yht =>
      if (yht.osasuoritusLista.forall(_.koulutusmoduuli.laajuusArvo(0.0) == 0.0)) HttpStatus.ok
      else validateYtoLaajuusVastaaOsaAlueita(yht)
    })
  }

  // Ahvenanmaan korotusta ei yleensä voi linkittää alkuperäiseen opiskeluoikeuteen, koska ennen käyttöönottoa
  // valmistuneiden tutkintoja ei ole Koskessa. Siellä korotuksen tunnistaa myös osasuoritusten korotettu-tiedosta.
  private def onKorotus(s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus): Boolean = s match {
    case _ if s.korotettuOpiskeluoikeusOid.isDefined => true
    case _: AhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus => s.rekursiivisetOsasuoritukset.exists {
      case k: Korotuksellinen => k.korotettu.isDefined
      case _ => false
    }
    case _ => false
  }

  private def validateOsittaisenYhteisenTutkinnonOsanLaajuus(osasuoritukset: List[Suoritus]): HttpStatus = {
    val ytos = osasuoritukset.collect { case yto: YhteisenTutkinnonOsanSuoritus => yto }
    HttpStatus.fold(ytos.map { yto =>
      if (!yto.arvioitu || yto.osasuoritusLista.isEmpty || yto.koulutusmoduuli.getLaajuus.isEmpty) HttpStatus.ok
      else validateYtoLaajuusVastaaOsaAlueita(yto)
    })
  }

  private def validateYtoLaajuusVastaaOsaAlueita(yto: Suoritus): HttpStatus = {
    val parentLaajuus = yto.koulutusmoduuli.laajuusArvo(0.0)
    val osaAlueidenSumma = yto.osasuoritusLista.map(_.koulutusmoduuli.laajuusArvo(0.0)).sum
    HttpStatus.validate(Math.abs(parentLaajuus - osaAlueidenSumma) < 0.001)(
      KoskiErrorCategory.badRequest.validation.laajuudet.osasuoritustenLaajuuksienSumma(
        s"Yhteisen tutkinnon osan '${yto.koulutusmoduuli.nimi.get("fi")}' laajuus $parentLaajuus ei vastaa osa-alueiden laajuuksien summaa $osaAlueidenSumma"))
  }

  private def validateAmmatillisenKorotus(ammatillinen: AmmatillinenOpiskeluoikeus): HttpStatus = {
    ammatillinen.suoritukset.headOption.map {
      case os: AmmatillisenTutkinnonOsittainenSuoritus if os.korotettuOpiskeluoikeusOid.isDefined =>
        validateKorotettuSuoritus(ammatillinen, os)
      case os: AmmatillisenTutkinnonOsittainenSuoritus if os.korotettuKeskiarvo.isDefined =>
        KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo()
      case os: AmmatillisenTutkinnonOsittainenSuoritus if os.rekursiivisetOsasuoritukset.exists {
        case s: Korotuksellinen => s.korotettu.isDefined
        case _ => false
      } => KoskiErrorCategory.badRequest.validation.ammatillinen.eiKorotuksenSuoritus()
      case _ => HttpStatus.ok
    }.getOrElse(HttpStatus.ok)
  }

  private def validateKorotettuSuoritus(oo: AmmatillinenOpiskeluoikeus, korotettuSuoritus: AmmatillisenTutkinnonOsittainenSuoritus): HttpStatus = {
    val oss = korotettuSuoritus.osasuoritukset.getOrElse(List.empty)
    val kaikkiKorotuksetEpäonnistuivatTaiTunnustettu = validateKaikkiKorotukselliset(
      korotettuSuoritus,
      k => k.korotettu.map(_.koodiarvo).contains("korotuksenyritys") || k.tunnustettu.isDefined
    )

    def validateOpiskeluoikeudenAlkamispäivä: HttpStatus = HttpStatus.validate(
      oo.alkamispäivä.exists(d => d.isAfter(LocalDate.of(2023, 6, 30)))
    )(KoskiErrorCategory.badRequest.validation.date.alkamispäivä("Ammatillisen korotuksen suorituksen opiskeluoikeus voi alkaa aikaisintaan 1.7.2023"))

    def osasuorituksetKorotettuTaiTunnustettu: HttpStatus = HttpStatus.validate(
      (!oo.onValmistunut && oss.isEmpty) || validateKaikkiKorotukselliset(korotettuSuoritus, k => k.korotettu.isDefined || k.tunnustettu.isDefined)
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus())

    def eiTunnustettujaTutkinnonOsanSuorituksia: HttpStatus = HttpStatus.validate(
      oss.forall {
        case os: MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.tunnustettu.isEmpty
        case os: YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.tunnustettu.isEmpty
        case _ => true
      }
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus("Muun tutkinnon osan tai yhteisen tutkinnon osan suoritus ei voi olla tunnustettu korotuksen opiskeluoikeudella"))

    def eiKorotuksiaEikäKorotettuaKeskiarvoa: HttpStatus = HttpStatus.validate(
      if(oo.onValmistunut && kaikkiKorotuksetEpäonnistuivatTaiTunnustettu) {
        korotettuSuoritus.korotettuKeskiarvo.isEmpty
      } else { true }
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo("Korotettua keskiarvoa ei voi siirtää jos kaikki korotuksen yritykset epäonnistuivat"))

    def valmistunutJaKorotettuKeskiarvo: HttpStatus = HttpStatus.validate(
      !oo.onValmistunut || (kaikkiKorotuksetEpäonnistuivatTaiTunnustettu && korotettuSuoritus.korotettuKeskiarvo.isEmpty) || korotettuSuoritus.korotettuKeskiarvo.isDefined
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo("Valmistuneella korotuksen suorituksella on oltava korotettu keskiarvo, kun sillä on onnistuneita korotuksia"))

    def katsotaanEronneeksiIlmanOsasuorituksia: HttpStatus = HttpStatus.validate(
      !oo.onKatsotaanEronneeksi || oss.isEmpty
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuOsasuoritus("Jos korotuksen suoritus on katsotaan eronneeksi -tilassa, ei suoritukselle voi siirtää osasuorituksia"))

    def katsotaanEronneeksiJaKorotettuKeskiarvo: HttpStatus = HttpStatus.validate(
      !oo.onKatsotaanEronneeksi || korotettuSuoritus.korotettuKeskiarvo.isEmpty
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotettuKeskiarvo("Jos korotuksen opiskeluoikeus on katsotaan eronneeksi -tilassa, ei suoritukselle voi siirtää korotettua keskiarvoa"))

    HttpStatus.fold(
      validateOpiskeluoikeudenAlkamispäivä,
      osasuorituksetKorotettuTaiTunnustettu,
      eiTunnustettujaTutkinnonOsanSuorituksia,
      eiKorotuksiaEikäKorotettuaKeskiarvoa,
      valmistunutJaKorotettuKeskiarvo,
      katsotaanEronneeksiIlmanOsasuorituksia,
      katsotaanEronneeksiJaKorotettuKeskiarvo
    )
  }

  private def validateKaikkiKorotukselliset(
    korotettuSuoritus: AmmatillisenTutkinnonOsittainenSuoritus,
    validateFun: Korotuksellinen => Boolean
  ): Boolean = {
    val rekursiivisetOsasuoritukset = korotettuSuoritus.rekursiivisetOsasuoritukset
    rekursiivisetOsasuoritukset.nonEmpty && rekursiivisetOsasuoritukset.forall{
      case k: Korotuksellinen => validateFun(k)
      case _ => true
    }
  }

  def validateKorotetunOpiskeluoikeudenLinkitysEiMuuttunut(
    oldState: KoskeenTallennettavaOpiskeluoikeus,
    newState: KoskeenTallennettavaOpiskeluoikeus
  ): HttpStatus = {
    def getKorotettuOpiskeluoikeusOid(s: AmmatillinenPäätasonSuoritus): Option[String] = s match {
      case s: AmmatillisenTutkinnonOsittainenSuoritus => s.korotettuOpiskeluoikeusOid
      case _ => None
    }

    (oldState, newState) match {
      case (oldOo: AmmatillinenOpiskeluoikeus, newOo: AmmatillinenOpiskeluoikeus) =>
        val oldLinkitykset = oldOo.suoritukset.flatMap(getKorotettuOpiskeluoikeusOid)
        val newLinkitykset = newOo.suoritukset.flatMap(getKorotettuOpiskeluoikeusOid)
        HttpStatus.validate(
          oldLinkitykset.isEmpty || oldLinkitykset.forall(oid => newLinkitykset.contains(oid))
        )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenLinkitys())
      case _ => HttpStatus.ok
    }
  }

  def validateKorotuksenAlkuperäinenOpiskeluoikeus(
    ammatillinen: AmmatillinenOpiskeluoikeus,
    henkilö: Option[Henkilö],
    koskiOpiskeluoikeudet: KoskiOpiskeluoikeusRepository
  )(implicit user: KoskiSpecificSession): HttpStatus = {
    val korotuksenSuoritus = ammatillinen.suoritukset.headOption.flatMap {
      case s: AmmatillisenTutkinnonOsittainenSuoritus if s.korotettuOpiskeluoikeusOid.isDefined => Some(s)
      case _ => None
    }

    if(korotuksenSuoritus.isEmpty) {
      HttpStatus.ok
    } else {
      val alkuperäinenOid = korotuksenSuoritus.flatMap(_.korotettuOpiskeluoikeusOid)
      val oppijaOids = korotuksenSuoritus
        .flatMap(_.korotettuOpiskeluoikeusOid)
        .flatMap(oid => koskiOpiskeluoikeudet.getOppijaOidsForOpiskeluoikeus(oid)(KoskiSpecificSession.systemUser).toOption)
        .getOrElse(List.empty)
      val alkuperäinenOpiskeluoikeus = koskiOpiskeluoikeudet
        .findByOppijaOids(oppijaOids)(KoskiSpecificSession.systemUser)
        .find(oo => oo.oid.isDefined && alkuperäinenOid == oo.oid)

      HttpStatus.fold(
        validateKorotuksenOppija(henkilö, oppijaOids),
        validateKorotuksenAlkuperäinenOpiskeluoikeusOnValmistunut(alkuperäinenOpiskeluoikeus),
        validateKorotuksenAlkuperäinenSuoritus(korotuksenSuoritus, alkuperäinenOpiskeluoikeus)
      )
    }
  }

  private def validateKorotuksenOppija(
    korotuksenHenkilö: Option[Henkilö],
    alkuperäisetOppijaOidit: List[Henkilö.Oid]
  ): HttpStatus = {
    val henkilöOid = korotuksenHenkilö.flatMap {
      case h: HenkilöWithOid => Some(h.oid)
      case _ => None
    }

    HttpStatus.validate(
      henkilöOid.exists(oid =>
        alkuperäisetOppijaOidit.contains(oid)
      )
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenOppija())
  }

  private def validateKorotuksenAlkuperäinenOpiskeluoikeusOnValmistunut(
    alkuperäinenOpiskeluoikeus: Option[Opiskeluoikeus]
  ): HttpStatus = {
    HttpStatus.validate(
      alkuperäinenOpiskeluoikeus.exists(_.tila.opiskeluoikeusjaksot.last.tila.koodiarvo == "valmistunut")
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenEiValmistunut())
  }

  private def validateKorotuksenAlkuperäinenSuoritus(
    korotuksenSuoritus: Option[AmmatillisenTutkinnonOsittainenSuoritus],
    alkuperäinenOpiskeluoikeus: Option[Opiskeluoikeus]
  ): HttpStatus = {
    val alkuperäisetSuoritukset = alkuperäinenOpiskeluoikeus.map(_.suoritukset).getOrElse(List.empty).flatMap {
      case s: AmmatillisenTutkinnonSuoritus => Some(s)
      case _ => None
    }

    val alkuperäinenSuoritus = alkuperäisetSuoritukset.find { s =>
      s.tyyppi.koodiarvo == "ammatillinentutkinto" &&
        s.koulutusmoduuli.tunniste.koodiarvo == korotuksenSuoritus.map(_.koulutusmoduuli.tunniste.koodiarvo).getOrElse("") &&
        s.koulutusmoduuli.perusteenDiaarinumero.nonEmpty && s.koulutusmoduuli.perusteenDiaarinumero == korotuksenSuoritus.flatMap(_.koulutusmoduuli.perusteenDiaarinumero) &&
        s.koulutusmoduuli.koulutustyyppi.map(_.koodiarvo).contains("1") &&
        s.koulutusmoduuli.koulutustyyppi.map(_.koodiarvo) == korotuksenSuoritus.flatMap(_.koulutusmoduuli.koulutustyyppi.map(_.koodiarvo))
    }

    val validateVastaavaAlkuperäinenSuoritusLöytyy = HttpStatus.validate(
      alkuperäinenSuoritus.isDefined
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenSuoritusEiVastaava())

    HttpStatus.fold(
      validateVastaavaAlkuperäinenSuoritusLöytyy,
      alkuperäinenSuoritus.map(s =>
        validateKorotetutOsasuorituksetjaAliosasuoritukset(korotuksenSuoritus, s)
      ).getOrElse(HttpStatus.ok)
    )
  }

  private def validateKorotetutOsasuorituksetjaAliosasuoritukset(
    korotuksenSuoritus: Option[AmmatillisenTutkinnonOsittainenSuoritus],
    alkuperäinenSuoritus: AmmatillisenTutkinnonSuoritus
  ): HttpStatus = {
    val korotetutOsasuoritukset = korotuksenSuoritus.flatMap(_.osasuoritukset).getOrElse(List.empty)
    HttpStatus.fold(
      validateKorotettujaVastaavatOsasuoritukset(korotetutOsasuoritukset, alkuperäinenSuoritus),
      validateKorotettujenOsasuoritustenLaajuus(korotetutOsasuoritukset),
      validateKorotettujenSamojenTutkinnonOsienMäärä(korotetutOsasuoritukset, alkuperäinenSuoritus)
    )
  }

  private def validateKorotettujaVastaavatOsasuoritukset(
    korotetutOsasuoritukset: List[OsittaisenAmmatillisenTutkinnonOsanSuoritus],
    alkuperäinenSuoritus: AmmatillisenTutkinnonSuoritus
  ): HttpStatus = {
    def validateVastaavaOsasuoritusLöytyy(
      korotettuOs: OsittaisenAmmatillisenTutkinnonOsanSuoritus,
      alkuperäisetOsasuoritukset: List[AmmatillisenTutkinnonOsanSuoritus]
    ): Boolean = {
      alkuperäisetOsasuoritukset.exists(aos =>
        korotettuOs.tyyppi.koodiarvo == aos.tyyppi.koodiarvo &&
          korotettuOs.koulutusmoduuli.tunniste.koodiarvo == aos.koulutusmoduuli.tunniste.koodiarvo &&
          Math.abs(korotettuOs.koulutusmoduuli.laajuusArvo(0.00) - aos.koulutusmoduuli.laajuusArvo(0.0)) < 0.001 &&
          korotettuOs.koulutusmoduuli.pakollinen == aos.koulutusmoduuli.pakollinen &&
          validateKorotuksellaAliosasuorituksia(korotettuOs) &&
          korotettuOs.osasuoritusLista.forall(s => validateAliosasuoritukset(s, aos.osasuoritusLista))
      )
    }

    def validateKorotuksellaAliosasuorituksia(
      korotettuOs: OsittaisenAmmatillisenTutkinnonOsanSuoritus
    ): Boolean = korotettuOs match {
      case os: YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.osasuoritusLista.nonEmpty
      case os: OsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus => os.osasuoritusLista.nonEmpty
      case _ => true
    }

    def validateAliosasuoritukset(
      korotettuAliOsasuoritus: Suoritus,
      alkuperäisetAliosasuoritukset: List[Suoritus]
    ): Boolean = korotettuAliOsasuoritus match {
      case korotettu: YhteisenTutkinnonOsanOsaAlueenSuoritus =>
        alkuperäisetAliosasuoritukset.exists(aaos =>
          validateVastaavaAliosasuoritusLöytyy(
            tutkinnonOsanKoodi = korotettu.koulutusmoduuli.tunniste.koodiarvo,
            laajuus = korotettu.koulutusmoduuli.laajuusArvo(0.0),
            pakollinen = korotettu.koulutusmoduuli.pakollinen,
            alkuperäinenAliosasuoritus = aaos
          )
        )
      case korotettu: MuidenOpintovalmiuksiaTukevienOpintojenSuoritus =>
        alkuperäisetAliosasuoritukset.exists(aaos =>
          validateVastaavaAliosasuoritusLöytyy(
            tutkinnonOsanKoodi = korotettu.koulutusmoduuli.tunniste.koodiarvo,
            laajuus = korotettu.koulutusmoduuli.laajuusArvo(0.0),
            pakollinen = false,
            alkuperäinenAliosasuoritus = aaos
          )
        )
      case _ => false
    }

    def validateVastaavaAliosasuoritusLöytyy(
      tutkinnonOsanKoodi: String,
      laajuus: Double,
      pakollinen: Boolean,
      alkuperäinenAliosasuoritus: Suoritus
    ): Boolean = alkuperäinenAliosasuoritus match {
      case aliosasuoritus: YhteisenTutkinnonOsanOsaAlueenSuoritus =>
        aliosasuoritus.koulutusmoduuli.tunniste.koodiarvo == tutkinnonOsanKoodi &&
          Math.abs(aliosasuoritus.koulutusmoduuli.laajuusArvo(0.0) - laajuus) < 0.001 &&
          aliosasuoritus.koulutusmoduuli.pakollinen == pakollinen
      case aliosasuoritus: Suoritus =>
        aliosasuoritus.koulutusmoduuli.tunniste.koodiarvo == tutkinnonOsanKoodi &&
          Math.abs(aliosasuoritus.koulutusmoduuli.laajuusArvo(0.0) - laajuus) < 0.001
    }

    HttpStatus.validate(
      korotetutOsasuoritukset.forall(os =>
        validateVastaavaOsasuoritusLöytyy(os, alkuperäinenSuoritus.osasuoritukset.getOrElse(List.empty))
      )
    )(KoskiErrorCategory.badRequest.validation.ammatillinen.alkuperäinenOsasuoritusEiVastaava())
  }

  private def validateKorotettujenOsasuoritustenLaajuus(
    korotetutOsasuoritukset: List[OsittaisenAmmatillisenTutkinnonOsanSuoritus]
  ): HttpStatus = HttpStatus.validate(
    korotetutOsasuoritukset.forall(os =>
      os.osasuoritukset.isEmpty ||
        Math.abs(
          os.koulutusmoduuli.laajuusArvo(0.0) - os.osasuoritusLista.map(_.koulutusmoduuli.laajuusArvo(0.0)).sum
        ) < 0.001
    )
  )(KoskiErrorCategory.badRequest.validation.ammatillinen.korotuksenLaajuus())

  private def validateKorotettujenSamojenTutkinnonOsienMäärä(
    korotetutOsasuoritukset: List[OsittaisenAmmatillisenTutkinnonOsanSuoritus],
    alkuperäinenSuoritus: AmmatillisenTutkinnonSuoritus
  ): HttpStatus = HttpStatus.validate(
    korotetutOsasuoritukset
      .groupBy(_.koulutusmoduuli.tunniste.koodiarvo)
      .forall {
        case (tutkinnonOsa, osasuoritukset) =>
          alkuperäinenSuoritus
            .osasuoritusLista
            .count(s => s.koulutusmoduuli.tunniste.koodiarvo == tutkinnonOsa) >= osasuoritukset.size
      }
  )(KoskiErrorCategory.badRequest.validation.ammatillinen.liikaaSamojaTutkinnonOsia())

  private def validateOpiskeluoikeudenArvionnit(oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus): HttpStatus =
    HttpStatus.fold(oo.suoritukset.map(pts => validateOsasuoritustenArvioinnit(pts.osasuoritukset)))

  private def validateOsasuoritustenArvioinnit(osasuoritukset: Option[List[Suoritus]]): HttpStatus =
    HttpStatus.fold(osasuoritukset.toList.flatten.map(validateSuorituksenArvioinnit))

  private def validateSuorituksenArvioinnit(suoritus: Suoritus): HttpStatus =
    HttpStatus.fold(
      validateArviointi(suoritus),
      validateOsasuoritustenArvioinnit(suoritus.osasuoritukset),
    )

  private def validateArviointi(suoritus: Suoritus): HttpStatus =
    HttpStatus.fold(suoritus.arviointi.toList.flatten.map { arviointi =>
      HttpStatus.validate(arviointi.hyväksytty) {
        val suorituksenNimi = suoritus.koulutusmoduuli.tunniste.getNimi.map(_.get("fi")).getOrElse(suoritus.koulutusmoduuli.tunniste.koodiarvo)
        KoskiErrorCategory.badRequest.validation.arviointi.epäsopivaArvosana(s"""Suorituksen "$suorituksenNimi" arvosana ei voi olla hylätty""")
      }
    })

  private def validateTutkinnonUusiinPerusteisiinSiirtyminen(oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus): HttpStatus = {
    val siirtynytUusiinTutkinnonPerusteisiin = oo.lisätiedot.exists(_.siirtynytUusiinTutkinnonPerusteisiin.contains(true))
    val katsotaanEronneeksi = oo.tila.opiskeluoikeusjaksot.exists(_.tila.koodiarvo == "katsotaaneronneeksi")

    HttpStatus.validate(!siirtynytUusiinTutkinnonPerusteisiin || katsotaanEronneeksi) {
      KoskiErrorCategory.badRequest.validation.tila.eiPäättävääTilaa("Opiskeluoikeudella, jonka lisätiedoissa on merkintä 'siirtynyt uusiin tutkinnon perusteisiin', pitää päättyä tilaan 'katsotaan eronneeksi'.")
    }
  }

  private def validatePaikallinenMuuAmmatillinenKoulutusRajapäivänJälkeen(
    config: Config,
    oo: AmmatillinenOpiskeluoikeus
  ): HttpStatus = {
    lazy val viimeinenSallittuAlkamispäivä = LocalDate.parse(config.getString("validaatiot.paikallinenMuuAmmatillinenKoulutusViimeinenAloituspäivä"))
    lazy val onAlkamispäiväRajapäivänJälkeen = oo.alkamispäivä.exists(ap => ap.isAfter(viimeinenSallittuAlkamispäivä))
    val onPaikallinenMuuAmmatillinenKoulutus = oo.suoritukset
      .map(_.koulutusmoduuli)
      .exists {
        case _: PaikallinenMuuAmmatillinenKoulutus => true
        case _ => false
      }

    HttpStatus.validate(!onPaikallinenMuuAmmatillinenKoulutus || !onAlkamispäiväRajapäivänJälkeen){
      KoskiErrorCategory.badRequest.validation.ammatillinen.paikallinenMuuAmmatillinenRajapäivänJälkeen()
    }
  }

  private def validateAikajaksotJaTilatVosUudistuksenRajapäivänJälkeen(
    config: Config,
    oo: AmmatillinenOpiskeluoikeus
  ): HttpStatus = {
    val viimeinenSallittuJaksonPäivä = LocalDate.parse(config.getString("validaatiot.ammatillinenVosUudistuksenAikajaksojenViimeinenKäyttöpäivä"))
    val isValidaatiotAstuneetVoimaan = LocalDate.now().isAfter(viimeinenSallittuJaksonPäivä)

    if (isValidaatiotAstuneetVoimaan) {
      HttpStatus.fold(
        validateAikajaksot(viimeinenSallittuJaksonPäivä, oo, oo.lisätiedot.flatMap(_.opiskeluvalmiuksiaTukevatOpinnot), "Opiskeluvalmiuksia tukevien opintojen"),
        validateAikajaksot(viimeinenSallittuJaksonPäivä, oo, oo.lisätiedot.flatMap(_.erityinenTuki), "Erityisen tuen"),
        validateAikajaksot(viimeinenSallittuJaksonPäivä, oo, oo.lisätiedot.flatMap(_.vaikeastiVammainen), "Vaikeasti vammaisille järjestetyn opetuksen"),
        validateAikajaksot(viimeinenSallittuJaksonPäivä, oo, oo.lisätiedot.flatMap(_.vammainenJaAvustaja), "Vammaisen ja avustajan"),
        validateLomaTilat(viimeinenSallittuJaksonPäivä, oo.tila.opiskeluoikeusjaksot)
      )
    } else HttpStatus.ok
  }

  def validateAikajaksot(viimeinenSallittuJaksonPäivä: LocalDate, oo: Opiskeluoikeus, jaksot: Option[List[Alkupäivällinen]], jaksonNimiVirheilmoitukseen: String): HttpStatus = {
    val ooAlkaaViimeisenKäyttöpäivänJälkeen = oo.alkamispäivä.exists(alkamispäivä => alkamispäivä.isAfter(viimeinenSallittuJaksonPäivä))
    val eiJaksoaOlemassa = jaksot.getOrElse(List.empty).isEmpty
    val jaksotAlkavatEnnenRajapäivää = jaksot.getOrElse(List.empty).forall(jakso => jakso.alku.isBefore(viimeinenSallittuJaksonPäivä.plusDays(1)))

    if (ooAlkaaViimeisenKäyttöpäivänJälkeen) {
      HttpStatus.validate(eiJaksoaOlemassa) {
        KoskiErrorCategory.badRequest.validation.ammatillinen.lisätietoRajapäivänJälkeenAlkavaOpiskeluoikeus(jaksonNimiVirheilmoitukseen)()
      }
    } else {
      HttpStatus.validate(eiJaksoaOlemassa || jaksotAlkavatEnnenRajapäivää) {
        KoskiErrorCategory.badRequest.validation.ammatillinen.lisätietoAlkaaRajapäivänJälkeen(jaksonNimiVirheilmoitukseen)()
      }
    }
  }

  def validateLomaTilat(viimeinenSallittuJaksonPäivä: LocalDate, tilat: List[KoskiLomanSallivaOpiskeluoikeusjakso]): HttpStatus = {
    val rajapäivänJälkeinenPäivä = viimeinenSallittuJaksonPäivä.plusDays(1)
    /**
     * Käy läpi opiskeluoikeuden tilat rekursiivisesti varhaisimmasta viimeisimpään.
     * Palauttaa validaatiovirheen, jos loma-tila on voimassa rajapäivän jälkeen.
     * Loma-tila on sallittu viimeisimpänä voimassa olevan tilana, kunnes rajapäivä ylitetään kalenteriajassa.
     */
    @tailrec
    def validateLomaPäättynytEnnenRajapäivää(
      tila: KoskiLomanSallivaOpiskeluoikeusjakso,
      loputTilat: List[KoskiLomanSallivaOpiskeluoikeusjakso]
    ): HttpStatus = (tila, loputTilat) match {
      case (tila, Nil) if tila.tila.koodiarvo == "loma" =>
        val lomaAlkaaEnnenRajapäivää = tila.alku.isBefore(rajapäivänJälkeinenPäivä)
        val nykyhetkiOnEnnenRajapäivää = LocalDate.now.isBefore(rajapäivänJälkeinenPäivä)

        HttpStatus.validate(lomaAlkaaEnnenRajapäivää && nykyhetkiOnEnnenRajapäivää) {
          KoskiErrorCategory.badRequest.validation.ammatillinen.lomaTilaRajapäivänJälkeen()
        }
      case (_, Nil) =>
        HttpStatus.ok
      case (tila, seuraavaTila :: loput) if tila.tila.koodiarvo == "loma" =>
        val lomaAlkaaEnnenRajapäivää = tila.alku.isBefore(rajapäivänJälkeinenPäivä)
        val lomaPäättyyEnnenRajapäivää = !seuraavaTila.alku.isAfter(rajapäivänJälkeinenPäivä)

        if (lomaAlkaaEnnenRajapäivää && lomaPäättyyEnnenRajapäivää) {
          validateLomaPäättynytEnnenRajapäivää(seuraavaTila, loput)
        } else {
          KoskiErrorCategory.badRequest.validation.ammatillinen.lomaTilaRajapäivänJälkeen()
        }
      case (_, seuraavaTila :: loput) =>
        validateLomaPäättynytEnnenRajapäivää(seuraavaTila, loput)
    }

    if (tilat.nonEmpty) {
      validateLomaPäättynytEnnenRajapäivää(tilat.head, tilat.tail)
    } else {
      HttpStatus.ok
    }
  }

  private def validateHenkilöstökoulutusVosUudistuksenRajapäivänJälkeen(
    config: Config,
    oo: AmmatillinenOpiskeluoikeus
  ): HttpStatus = {
    lazy val viimeinenSallittuAlkamispäivä = LocalDate.parse(config.getString("validaatiot.ammatillinenVosUudistuksenAikajaksojenViimeinenKäyttöpäivä"))
    lazy val onAlkamispäiväEnnenRajapäivää = oo.alkamispäivä.exists(ap => ap.isBefore(viimeinenSallittuAlkamispäivä.plusDays(1)))
    val eiOleHenkilöstökoulutusta = !oo.lisätiedot.exists(_.henkilöstökoulutus)
    val isValidaatiotAstuneetVoimaan = LocalDate.now().isAfter(viimeinenSallittuAlkamispäivä)

    if (isValidaatiotAstuneetVoimaan) {
      HttpStatus.validate(eiOleHenkilöstökoulutusta || onAlkamispäiväEnnenRajapäivää){
        KoskiErrorCategory.badRequest.validation.ammatillinen.henkilöstökoulutusRajapäivänJälkeen()
      }
    } else HttpStatus.ok
  }

  private def validateOsatutkintotavoitteisenValmistuminen(ammatillinen: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus, isKuoriopiskeluoikeus: => Boolean): HttpStatus = {
    HttpStatus.fold(
      ammatillinen.suoritukset.collect {
        case s: MannerSuomenTaiAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus if s.valmis && !isKuoriopiskeluoikeus => s
      }.map { suoritus =>
        val osasuoritukset = suoritus.osasuoritukset.getOrElse(List.empty)
        val onAmmatillinenTaiYhteinenTutkinnonOsaValmis = osasuoritukset.exists {
          case os: MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.valmis
          case os: YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus => os.valmis
          case _ => false
        }
        HttpStatus.validate(onAmmatillinenTaiYhteinenTutkinnonOsaValmis) {
          KoskiErrorCategory.badRequest.validation.ammatillinen.osatutkintotavoitteisenValmistuminen()
        }
      }
    )
  }

  private val viestintäJaVuorovaikutusKielivalinnallaKoodiarvot = Set(
    "VVTK", "VVTK26", "VVAI", "VVAI22", "VVAI26", "VVVK", "VVVK26"
  )

  private def validateViestintäJaVuorovaikutusOsaAlueetEiValtakunnallisina(
    oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus
  ): HttpStatus = {
    val virheellisetKoodiarvot = oo.suoritukset
      .flatMap(_.osasuoritukset.getOrElse(List.empty))
      .flatMap(_.osasuoritusLista)
      .collect {
        case s: YhteisenTutkinnonOsanOsaAlueenSuoritus =>
          s.koulutusmoduuli match {
            case v: ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue
              if viestintäJaVuorovaikutusKielivalinnallaKoodiarvot.contains(v.tunniste.koodiarvo) =>
              Some(v.tunniste.koodiarvo)
            case _ => None
          }
      }
      .flatten

    HttpStatus.fold(
      virheellisetKoodiarvot.map(koodiarvo =>
        KoskiErrorCategory.badRequest.validation.ammatillinen.viestintäJaVuorovaikutusOsaAlueVäärässäHaarassa(koodiarvo)()
      )
    )
  }

  private val viestintäJaVuorovaikutus26Koodiarvot = Set(
    "VVTK26", "VVAI26", "VVVK26"
  )

  private def validateViestintäJaVuorovaikutus26KoodiarvotEiSallittuEnnen2026(
    oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus, config: Config
  ): HttpStatus = {
    val rajapäivä = LocalDate.parse(config.getString("validaatiot.ammatillinenViestintäJaVuorovaikutusKoodit26Rajapäivä"))
    val onAlkamispäiväEnnenRajapäivää = oo.alkamispäivä.exists(_.isBefore(rajapäivä))

    if (!onAlkamispäiväEnnenRajapäivää) {
      HttpStatus.ok
    } else {
      val virheelliset26Koodiarvot = oo.suoritukset
        .flatMap(_.osasuoritukset.getOrElse(List.empty))
        .flatMap(_.osasuoritusLista)
        .collect {
          case s: YhteisenTutkinnonOsanOsaAlueenSuoritus =>
            s.koulutusmoduuli match {
              case v: AmmatillisenTutkinnonViestintäJaVuorovaikutusKielivalinnalla
                if viestintäJaVuorovaikutus26Koodiarvot.contains(v.tunniste.koodiarvo) =>
                Some(v.tunniste.koodiarvo)
              case _ => None
            }
        }
        .flatten

      HttpStatus.fold(
        virheelliset26Koodiarvot.map(koodiarvo =>
          KoskiErrorCategory.badRequest.validation.ammatillinen.viestintäJaVuorovaikutus26KoodiarvoEnnenRajapäivää(koodiarvo)()
        )
      )
    }
  }

  private def validateNäyttöjenSuoritusajat(oo: MannerSuomenTaiAhvenanmaanAmmatillinenOpiskeluoikeus): HttpStatus = {
    val suorituksetJaNäytöt = oo.suoritukset.flatMap(_.rekursiivisetOsasuoritukset).collect {
      case s: MahdollisestiToiseenTutkintoonLiittyväTutkinnonOsanSuoritus => s.näyttö.map((s, _))
    }.flatten

    HttpStatus.fold(suorituksetJaNäytöt.flatMap { case (suoritus, näyttö) => näyttö.suoritusaika.map((suoritus, _)) }.map { case (suoritus, aika) =>
      HttpStatus.validate(aika.alku.isBefore(aika.loppu) || (aika.alku == aika.loppu)) {
        val osasuorituksenNimi = suoritus.koulutusmoduuli.tunniste.getNimi.map(_.get("fi")).getOrElse(suoritus.koulutusmoduuli.tunniste.koodiarvo)
        KoskiErrorCategory.badRequest.validation.date.näytönSuoritusaika(s"""Osasuorituksen '$osasuorituksenNimi' näytön päättymispäivä on ennen alkamispäivää""")
      }
    })
  }
}
