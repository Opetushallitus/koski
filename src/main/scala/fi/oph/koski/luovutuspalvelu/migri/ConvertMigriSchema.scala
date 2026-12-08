package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.schema._


object ConvertMigriSchema {

  def convert(oppija: Oppija): Option[MigriOppija] = {
    val opiskeluoikeudet = oppija.opiskeluoikeudet
      .filter(migriäKiinnostavaOpiskeluoikeus)
      .flatMap(opiskeluoikeus => {
        val suoritukset = opiskeluoikeus.suoritukset.filter(migriäKiinnostavaPäätasonSuoritus)
        if (suoritukset.isEmpty) {
          None
        } else {
          Some(opiskeluoikeus.withSuoritukset(suoritukset))
        }
      })

    if (opiskeluoikeudet.isEmpty) {
      None
    } else {
      Some(MigriOppija(convertHenkilö(oppija.henkilö), opiskeluoikeudet.map(convertOpiskeluoikeus).toList))
    }
  }

  def convertYki(henkilö: Henkilö, opiskeluoikeudet: Seq[Opiskeluoikeus]): Option[MigriOppija] = {
    val ykit = opiskeluoikeudet.collect {
      case oo: KielitutkinnonOpiskeluoikeus if oo.isYleinenKielitutkinto => convertYkiOpiskeluoikeus(oo)
    }.toList

    if (ykit.isEmpty) {
      None
    } else {
      Some(MigriOppija(convertHenkilö(henkilö), opiskeluoikeudet = Nil, ykitiedot = Some(ykit)))
    }
  }

  private def convertYkiOpiskeluoikeus(oo: KielitutkinnonOpiskeluoikeus): MigriYkiOpiskeluoikeus =
    MigriYkiOpiskeluoikeus(
      oid = oo.oid,
      versionumero = oo.versionumero,
      oppilaitos = oo.oppilaitos,
      koulutustoimija = oo.koulutustoimija,
      tila = oo.tila,
      suoritukset = oo.suoritukset.collect { case s: YleisenKielitutkinnonSuoritus => s },
      tyyppi = oo.tyyppi,
      aikaleima = oo.aikaleima,
      alkamispäivä = oo.alkamispäivä,
      päättymispäivä = oo.päättymispäivä,
    )

  private[luovutuspalvelu] def migriäKiinnostavaOpiskeluoikeus(opiskeluoikeus: Opiskeluoikeus) = opiskeluoikeus match {
    case _: AikuistenPerusopetuksenOpiskeluoikeus |
         _: AmmatillinenOpiskeluoikeus |
         _: DIAOpiskeluoikeus |
         _: IBOpiskeluoikeus |
         _: InternationalSchoolOpiskeluoikeus |
         // TODO: TOR-1685 Eurooppalainen koulu ja TOR-2052 EB-tutkinto: Pitää lisätä tietoluovutussopimuksiin ensin
         _: KorkeakoulunOpiskeluoikeus |
         _: LukionOpiskeluoikeus |
         _: PerusopetuksenOpiskeluoikeus |
         _: YlioppilastutkinnonOpiskeluoikeus => true
    case _ => false
  }

  private def migriäKiinnostavaPäätasonSuoritus(suoritus: PäätasonSuoritus)= suoritus match {
    case _: AikuistenPerusopetuksenOppimääränSuoritus |
         _: AmmatillisenTutkinnonOsittainenSuoritus |
         _: AmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus |
         _: AmmatillisenTutkinnonSuoritus |
         _: DIAValmistavanVaiheenSuoritus |
         _: DIATutkinnonSuoritus |
         _: IBTutkinnonSuoritus |
         _: PreIBSuoritus2015 |
         _: PreIBSuoritus2019 |
         _: DiplomaVuosiluokanSuoritus |
         // TODO: TOR-1685 Eurooppalainen koulu ja TOR-2052 EB-tutkinto: Pitää lisätä tietoluovutussopimuksiin ensin
         _: KorkeakoulunOpintojaksonSuoritus |
         _: KorkeakoulututkinnonSuoritus |
         _: MuuKorkeakoulunSuoritus |
         _: LukionOppimääränSuoritus2015 |
         _: LukionOppimääränSuoritus2019 |
         _: NuortenPerusopetuksenOppimääränSuoritus |
         _: PerusopetuksenVuosiluokanSuoritus |
         _: YlioppilastutkinnonSuoritus => true
    case _ => false
  }

  private def convertHenkilö(h: Henkilö) = h match {
    case henkilö: TäydellisetHenkilötiedot =>
      MigriHenkilo(
        oid = henkilö.oid,
        hetu = henkilö.hetu,
        syntymäaika = henkilö.syntymäaika,
        etunimet = henkilö.etunimet,
        sukunimi = henkilö.sukunimi,
        kansalaisuus = henkilö.kansalaisuus
      )
    case _ => throw new RuntimeException("Unreachable match arm, expected TäydellisetHenkilötiedot, got " + h.toString)
  }

  private def convertOpiskeluoikeus(opiskeluoikeus: Opiskeluoikeus): MigriOpiskeluoikeus = {
    val oid = opiskeluoikeus.oid
    val oppilaitos = opiskeluoikeus.oppilaitos.map(_.nimi).map(MigriOppilaitos)
    val tila = MigriOpiskeluoikeudenTila(opiskeluoikeus.tila.opiskeluoikeusjaksot.map(jakso => MigriOpiskeluoikeusJakso(jakso.alku, jakso.tila)))
    val arvioituPäättymispäivä = opiskeluoikeus.arvioituPäättymispäivä
    val alkamispäivä = opiskeluoikeus.alkamispäivä
    val päättymispäivä = opiskeluoikeus.päättymispäivä
    val tyyppi = opiskeluoikeus.tyyppi
    val kentät = opiskeluoikeus.suoritukset.map(suorituksenKentät)
    def ulkomaanjaksot(jaksot: Option[List[Ulkomaanjakso]]) = jaksot.map(_.map(jakso => Aikajakso(jakso.alku, jakso.loppu)))

    opiskeluoikeus match {
      case oo: AikuistenPerusopetuksenOpiskeluoikeus => MigriAikuistenPerusopetuksenOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriAikuistenPerusopetuksenOpiskeluoikeudenLisätiedot(l.majoitusetu, l.sisäoppilaitosmainenMajoitus)),
        kentät.map(k => MigriAikuistenPerusopetuksenSuoritus(aikuistenPerusopetuksenSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suoritustapa, k.suorituskieli, k.tyyppi, k.osasuoritukset.map(_.map(aikuistenPerusopetuksenOsasuoritus)))))
      case oo: AmmatillinenOpiskeluoikeus => MigriAmmatillinenOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos,
        MigriAmmatillisenOpiskeluoikeudenTila(oo.tila.opiskeluoikeusjaksot.map(j => MigriAmmatillinenOpiskeluoikeusjakso(j.alku, j.tila, j.opintojenRahoitus))),
        arvioituPäättymispäivä, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriAmmatillisenOpiskeluoikeudenLisätiedot(
          l.majoitus, l.sisäoppilaitosmainenMajoitus, ulkomaanjaksot(l.ulkomaanjaksot), Some(l.koulutusvienti))),
        kentät.map(k => MigriAmmatillisenTutkinnonSuoritus(ammatillisenTutkinnonSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suoritustapa, k.suorituskieli, k.tyyppi, k.tutkintonimike, k.alkamispäivä, k.osaamisenHankkimistapa, k.osasuoritukset.map(_.map(ammatillisenOsasuoritus)))))
      case oo: DIAOpiskeluoikeus => MigriDIAOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, arvioituPäättymispäivä, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriDIAOpiskeluoikeudenLisätiedot(ulkomaanjaksot(l.ulkomaanjaksot))),
        kentät.map(k => MigriDIASuoritus(diaSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suorituskieli, k.tyyppi, k.osasuoritukset.map(_.map(diaOsasuoritus)))))
      case oo: IBOpiskeluoikeus => MigriIBOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, arvioituPäättymispäivä, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriLukionOpiskeluoikeudenLisätiedot(l.sisäoppilaitosmainenMajoitus, ulkomaanjaksot(l.ulkomaanjaksot))),
        kentät.map(k => MigriIBSuoritus(ibSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suorituskieli, k.tyyppi, k.theoryOfKnowledge, k.extendedEssay, k.creativityActionService, k.osasuoritukset.map(_.map(ibOsasuoritus)))))
      case oo: InternationalSchoolOpiskeluoikeus => MigriInternationalSchoolOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, arvioituPäättymispäivä, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriInternationalSchoolOpiskeluoikeudenLisätiedot(ulkomaanjaksot(l.ulkomaanjaksot))),
        kentät.map(k => MigriInternationalSchoolSuoritus(internationalSchoolSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suorituskieli, k.tyyppi, k.alkamispäivä, k.osasuoritukset.map(_.map(internationalSchoolOsasuoritus)))))
      case oo: KorkeakoulunOpiskeluoikeus => MigriKorkeakoulunOpiskeluoikeus(
        oid, oppilaitos, tila, arvioituPäättymispäivä, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriKorkeakoulunOpiskeluoikeudenLisätiedot(
          virtaOpiskeluoikeudenTyyppi = l.virtaOpiskeluoikeudenTyyppi,
          lukukausiIlmoittautuminen = l.lukukausiIlmoittautuminen.map(ilmo =>
            MigriLukukausi_Ilmoittautuminen(
              ilmoittautumisjaksot = ilmo.ilmoittautumisjaksot.map(jakso =>
                MigriLukukausi_Ilmoittautumisjakso(
                  alku = jakso.alku,
                  loppu = jakso.loppu,
                  tila = jakso.tila,
                  maksetutLukuvuosimaksut = jakso.maksetutLukuvuosimaksut.map(maksu =>
                    MigriLukuvuosi_IlmoittautumisjaksonLukuvuosiMaksu(
                      maksettu = maksu.maksettu,
                      summa = maksu.summa,
                      apuraha = maksu.apuraha
                    )
                  )
                )
              )
            )
          ),
          maksettavatLukuvuosimaksut = l.maksettavatLukuvuosimaksut.map(_.toList),
          rahoituslähdeJaksot = l.rahoituslähdeJaksot
        )),
        kentät.map(k => MigriKorkeakoulunSuoritus(korkeakoulunSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.arviointi, k.vahvistus, k.suorituskieli, k.tyyppi, k.osasuoritukset.map(_.map(korkeakoulunOsasuoritus)), k.luokittelu)),
        oo.luokittelu)
      case oo: LukionOpiskeluoikeus => MigriLukionOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, arvioituPäättymispäivä, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriLukionOpiskeluoikeudenLisätiedot(l.sisäoppilaitosmainenMajoitus, ulkomaanjaksot(l.ulkomaanjaksot))),
        kentät.map(k => MigriLukionSuoritus(lukionSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suorituskieli, k.tyyppi, k.oppimäärä, k.suoritettuErityisenäTutkintona, k.osasuoritukset.map(_.map(lukionOsasuoritus)))))
      case oo: PerusopetuksenOpiskeluoikeus => MigriPerusopetuksenOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, alkamispäivä, päättymispäivä, tyyppi,
        oo.lisätiedot.map(l => MigriPerusopetuksenOpiskeluoikeudenLisätiedot(l.majoitusetu, l.sisäoppilaitosmainenMajoitus)),
        kentät.map(k => MigriPerusopetuksenSuoritus(perusopetuksenSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.suoritustapa, k.suorituskieli, k.tyyppi, k.alkamispäivä, k.luokka, k.osasuoritukset.map(_.map(perusopetuksenOsasuoritus)))))
      case oo: YlioppilastutkinnonOpiskeluoikeus => MigriYlioppilastutkinnonOpiskeluoikeus(
        oid, oo.aikaleima, oppilaitos, tila, alkamispäivä, päättymispäivä, tyyppi,
        kentät.map(k => MigriYlioppilastutkinnonSuoritus(ylioppilastutkinnonSuorituksenKoulutusmoduuli(k.koulutusmoduuli), k.vahvistus, k.tyyppi, k.pakollisetKokeetSuoritettu, k.osasuoritukset.map(_.map(ylioppilastutkinnonOsasuoritus)))))
      case oo => throw new IllegalArgumentException(s"Migrille ei palauteta opiskeluoikeustyyppiä ${oo.tyyppi.koodiarvo}")
    }
  }

  private def aikuistenPerusopetuksenOsasuoritus(o: OsasuorituksenKentät) =
    MigriAikuistenPerusopetuksenOsasuoritus(aikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi, o.osasuoritukset.map(_.map(oo =>
      MigriAikuistenPerusopetuksenOsasuorituksenOsasuoritus(aikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli(oo.koulutusmoduuli), oo.arviointi, oo.tyyppi, oo.tunnustettu)
    )))

  private def ammatillisenOsasuoritus(o: OsasuorituksenKentät) =
    MigriAmmatillisenOsasuoritus(ammatillisenOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi, o.tutkinnonOsanRyhmä, o.tutkinto, o.tunnustettu, o.lisätiedot, o.osasuoritukset.map(_.map(oo =>
      MigriAmmatillisenOsasuorituksenOsasuoritus(ammatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli(oo.koulutusmoduuli), oo.arviointi, oo.tyyppi, oo.tunnustettu, oo.lisätiedot)
    )))

  private def diaOsasuoritus(o: OsasuorituksenKentät) =
    MigriDIAOsasuoritus(diaOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.tyyppi, o.osasuoritukset.map(_.map(oo =>
      MigriDIAOsasuorituksenOsasuoritus(diaOsasuorituksenOsasuorituksenKoulutusmoduuli(oo.koulutusmoduuli), oo.arviointi, oo.tyyppi, oo.tunnustettu)
    )))

  private def ibOsasuoritus(o: OsasuorituksenKentät) =
    MigriIBOsasuoritus(ibOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi, o.osasuoritukset.map(_.map(oo =>
      MigriIBOsasuorituksenOsasuoritus(ibOsasuorituksenOsasuorituksenKoulutusmoduuli(oo.koulutusmoduuli), oo.arviointi, oo.tyyppi, oo.tunnustettu)
    )), o.suoritettuErityisenäTutkintona)

  private def internationalSchoolOsasuoritus(o: OsasuorituksenKentät) =
    MigriInternationalSchoolOsasuoritus(internationalSchoolOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi)

  private def korkeakoulunOsasuoritus(o: OsasuorituksenKentät) =
    MigriKorkeakoulunOsasuoritus(korkeakoulunOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi, o.osasuoritukset.map(_.map(oo =>
      MigriKorkeakoulunOsasuorituksenOsasuoritus(korkeakoulunOsasuorituksenOsasuorituksenKoulutusmoduuli(oo.koulutusmoduuli), oo.arviointi, oo.tyyppi)
    )), o.luokittelu)

  private def lukionOsasuoritus(o: OsasuorituksenKentät) =
    MigriLukionOsasuoritus(lukionOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi, o.osasuoritukset.map(_.map(oo =>
      MigriLukionOsasuorituksenOsasuoritus(lukionOsasuorituksenOsasuorituksenKoulutusmoduuli(oo.koulutusmoduuli), oo.arviointi, oo.tyyppi, oo.tunnustettu)
    )), o.suoritettuErityisenäTutkintona)

  private def perusopetuksenOsasuoritus(o: OsasuorituksenKentät) =
    MigriPerusopetuksenOsasuoritus(perusopetuksenOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi)

  private def ylioppilastutkinnonOsasuoritus(o: OsasuorituksenKentät) =
    MigriYlioppilastutkinnonOsasuoritus(ylioppilastutkinnonOsasuorituksenKoulutusmoduuli(o.koulutusmoduuli), o.arviointi, o.tyyppi)

  private def aikuistenPerusopetuksenSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriAikuistenPerusopetuksenSuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def aikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, kieli(m), pakollinen(m), m.getLaajuus)

  private def aikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriAikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, m.getLaajuus)

  private def ammatillisenTutkinnonSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def ammatillisenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriAmmatillisenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, pakollinen(m), m.getLaajuus)

  private def ammatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriAmmatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, kieli(m), pakollinen(m), m.getLaajuus)

  private def diaSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriDIASuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def diaOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriDIAOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, kieli(m), m.getLaajuus)

  private def diaOsasuorituksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriDIAOsasuorituksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, m.getLaajuus)

  private def ibSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriIBSuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def ibOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriIBOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, oppimäärä(m), kieli(m), pakollinen(m), m.getLaajuus, aine(m))

  private def ibOsasuorituksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriIBOsasuorituksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, pakollinen(m), m.getLaajuus)

  private def internationalSchoolSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriInternationalSchoolSuorituksenKoulutusmoduuli(tunniste(m), diplomaType(m), m.nimi)

  private def internationalSchoolOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriInternationalSchoolOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, kieli(m))

  private def korkeakoulunSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriKorkeakoulunSuorituksenKoulutusmoduuli(tunniste(m), m.nimi, m.getLaajuus)

  private def korkeakoulunOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriKorkeakoulunOsasuorituksenKoulutusmoduuli(paikallinenTunniste(m), m.nimi, m.getLaajuus)

  private def korkeakoulunOsasuorituksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriKorkeakoulunOsasuorituksenOsasuorituksenKoulutusmoduuli(paikallinenTunniste(m), m.nimi, m.getLaajuus)

  private def lukionSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriLukionSuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def lukionOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriLukionOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, oppimäärä(m), kieli(m), pakollinen(m), m.getLaajuus)

  private def lukionOsasuorituksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriLukionOsasuorituksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, pakollinen(m), m.getLaajuus)

  private def perusopetuksenSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriPerusopetuksenSuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def perusopetuksenOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriPerusopetuksenOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi, kieli(m), pakollinen(m), m.getLaajuus)

  private def ylioppilastutkinnonSuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def ylioppilastutkinnonOsasuorituksenKoulutusmoduuli(m: Koulutusmoduuli) =
    MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli(tunniste(m), m.nimi)

  private def tunniste(m: Koulutusmoduuli) = convertKoodistoviite(m.tunniste)

  private def paikallinenTunniste(m: Koulutusmoduuli) = m.tunniste match {
    case p: PaikallinenKoodiviite => MigriPaikallinenKoodi(p.koodiarvo, p.nimi)
    case k => throw new IllegalArgumentException(s"Odotettiin paikallista koodia, saatiin ${k.koodiarvo}")
  }

  private def diplomaType(m: Koulutusmoduuli) = m match {
    case x: DiplomaLuokkaAste => Some(x.diplomaType)
    // TODO: TOR-1685 Eurooppalainen koulu ja TOR-2052 EB-tutkinto: Pitää lisätä tietoluovutussopimuksiin ensin
    case _ => None
  }

  private def oppimäärä(m: Koulutusmoduuli) = m match {
    case x: Oppimäärä => Some(x.oppimäärä)
    case _ => None
  }

  private def kieli(m: Koulutusmoduuli) = m match {
    case x: Kieliaine => Some(x.kieli)
    case _ => None
  }

  private def pakollinen(m: Koulutusmoduuli) = m match {
    case x: Valinnaisuus => Some(x.pakollinen)
    case _ => None
  }

  private def aine(m: Koulutusmoduuli) = m match {
    case x: IBDPCoreOppiaineExtendedEssay => Some(x.aine)
    case _ => None
  }

  private def suorituksenKentät(suoritus: PäätasonSuoritus): SuorituksenKentät =
    SuorituksenKentät(
      koulutusmoduuli = suoritus.koulutusmoduuli,
      arviointi = suoritus.arviointi.map(_.map(a =>
        MigriArviointi(
          arvosana = convertKoodistoviite(a.arvosana),
          hyväksytty = a.hyväksytty,
          arviointiPäivä = a.arviointipäivä
        )
      )),
      vahvistus = suoritus.vahvistus.map(v => MigriVahvistus(päivä = v.päivä)),
      suoritustapa = suoritus match {
        case x: AmmatillisenTutkinnonOsittainenTaiKokoSuoritus => Some(x.suoritustapa)
        case x: SuoritustavallinenPerusopetuksenSuoritus => Some(x.suoritustapa)
        case x: SuoritustapanaMahdollisestiErityinenTutkinto => x.suoritustapa
        case _ => None
      },
      suorituskieli = suoritus match {
        case s: Suorituskielellinen => Some(s.suorituskieli)
        case s: MahdollisestiSuorituskielellinen => s.suorituskieli
        case _ => None
      },
      tyyppi = suoritus.tyyppi,
      tutkintonimike = suoritus match {
        case x: Tutkintonimikkeellinen => x.tutkintonimike
        case _ => None
      },
      alkamispäivä = suoritus.alkamispäivä,
      osaamisenHankkimistapa = suoritus match {
        case x: OsaamisenHankkimistavallinen => x.osaamisenHankkimistavat.map(_.map(jakso =>
          MigriOsaamisenHankkimistapajakso(
            alku = jakso.alku,
            loppu = jakso.loppu,
            osaamisenHankkimistapa = MigriOsaamisenHankkimistapa(
              tunniste = jakso.osaamisenHankkimistapa.tunniste,
              oppisopimus = jakso.osaamisenHankkimistapa match {
                case x: OppisopimuksellinenOsaamisenHankkimistapa => Some(MigriOppisopimus(x.oppisopimus.työnantaja))
                case _ => None
              }
            )
          )
        ))
        case _ => None
      },
      theoryOfKnowledge = suoritus match {
        case x: IBTutkinnonSuoritus => x.theoryOfKnowledge
        case _ => None
      },
      extendedEssay = suoritus match {
        case x: IBTutkinnonSuoritus => x.extendedEssay
        case _ => None
      },
      creativityActionService = suoritus match {
        case x: IBTutkinnonSuoritus => x.creativityActionService
        case _ => None
      },
      oppimäärä = suoritus match {
        case x: Oppimäärällinen => Some(x.oppimäärä)
        case _ => None
      },
      suoritettuErityisenäTutkintona = suoritus match {
        case x: SuoritettavissaErityisenäTutkintona2019 => Some(x.suoritettuErityisenäTutkintona)
        case _ => None
      },
      luokka = suoritus match {
        case x: PerusopetuksenLisäopetuksenSuoritus => x.luokka
        case x: PerusopetuksenVuosiluokanSuoritus => Some(x.luokka)
        case _ => None
      },
      pakollisetKokeetSuoritettu = suoritus match {
        case x: YlioppilastutkinnonSuoritus => Some(x.pakollisetKokeetSuoritettu)
        case _ => None
      },
      luokittelu = suoritus match {
        case x: KorkeakoulunOpintojaksonSuoritus => x.luokittelu
        case _ => None
      },
      // Toiminta-alueittain opiskelu on luottamuksellinen tieto, eikä Migrillä ole siihen oikeutta.
      osasuoritukset = suoritus.osasuoritukset.map(_.filterNot(_.isInstanceOf[PerusopetuksenToiminta_AlueenSuoritus]).map(osasuoritus =>
        OsasuorituksenKentät(
          koulutusmoduuli = osasuoritus.koulutusmoduuli,
          arviointi = osasuoritus.arviointi.map(_.map(a =>
            MigriArviointi(
              arvosana = convertKoodistoviite(a.arvosana),
              hyväksytty = a.hyväksytty,
              arviointiPäivä = a.arviointipäivä
            )
          )),
          tyyppi = osasuoritus.tyyppi,
          tutkinnonOsanRyhmä = osasuoritus match {
            case s: TutkinnonOsanSuoritus => s.tutkinnonOsanRyhmä
            case _ => None
          },
          tutkinto = osasuoritus match {
            case s: ToiseenTutkintoonLiittyvä => Some(
              MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli(convertKoodistoviite(s.tutkinto.tunniste), s.tutkinto.nimi)
            )
            case s: MahdollisestiToiseenTutkintoonLiittyvä => s.tutkinto.map(t =>
              MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli(convertKoodistoviite(t.tunniste), t.nimi)
            )
            case _ => None
          },
          tunnustettu = osasuoritus match {
            case x: MahdollisestiTunnustettu =>
              x.tunnustettu.map(tunnustaminen => MigriOsaamisenTunnustaminen(tunnustaminen.selite))
            case _ => None
          },
          lisätiedot = osasuoritus match {
            case x: AmmatillisenTutkinnonOsanLisätiedollinen
              if lisätiedotKoodiarvonTunnisteEquals("mukautettu", osasuoritus) =>
              x.lisätiedot
            case _ => None
          },
          suoritettuErityisenäTutkintona = osasuoritus match {
            case x: SuoritettavissaErityisenäTutkintona2019 => Some(x.suoritettuErityisenäTutkintona)
            case _ => None
          },
          luokittelu = suoritus match {
            case x: KorkeakoulunOpintojaksonSuoritus => x.luokittelu
            case _ => None
          },
          osasuoritukset = osasuoritus.osasuoritukset.map(_.map(osasuorituksenOsasuoritus =>
            OsasuorituksenOsasuorituksenKentät(
              koulutusmoduuli = osasuorituksenOsasuoritus.koulutusmoduuli,
              arviointi = osasuorituksenOsasuoritus.arviointi.map(_.map(a =>
                MigriArviointi(
                  arvosana = convertKoodistoviite(a.arvosana),
                  hyväksytty = a.hyväksytty,
                  arviointiPäivä = a.arviointipäivä
                )
              )),
              tyyppi = osasuorituksenOsasuoritus.tyyppi,
              tunnustettu = osasuorituksenOsasuoritus  match {
                case x: MahdollisestiTunnustettu =>
                  x.tunnustettu.map(tunnustaminen => MigriOsaamisenTunnustaminen(tunnustaminen.selite))
                case _ => None
              },
              lisätiedot = osasuorituksenOsasuoritus match {
                case x: AmmatillisenTutkinnonOsanLisätiedollinen
                  if lisätiedotKoodiarvonTunnisteEquals("mukautettu", osasuorituksenOsasuoritus) =>
                  x.lisätiedot
                case _ => None
              }
            )
          ))
        )
      ))
    )

  private def convertKoodistoviite(koodiviite: KoodiViite): MigriKoodiviite = {
    koodiviite match {
      case k: Koodistokoodiviite => MigriKoodistokoodiviite(k.koodiarvo, k.nimi, k.lyhytNimi, k.koodistoUri, k.koodistoVersio)
      case p: PaikallinenKoodiviite => MigriPaikallinenKoodi(p.koodiarvo, p.nimi)
    }
  }

  private def lisätiedotKoodiarvonTunnisteEquals(koodiarvo: String, suoritus: Suoritus): Boolean = suoritus match {
    case t: AmmatillisenTutkinnonOsanLisätiedollinen => t.lisätiedot.exists(_.exists(_.tunniste.koodiarvo == koodiarvo))
    case _ => false
  }

  // Päätason suorituksen kentät kaikille tyypeille; kukin opiskeluoikeustyyppi poimii omansa.
  private case class SuorituksenKentät(
    koulutusmoduuli: Koulutusmoduuli,
    arviointi: Option[List[MigriArviointi]],
    vahvistus: Option[MigriVahvistus],
    suoritustapa: Option[Koodistokoodiviite],
    suorituskieli: Option[Koodistokoodiviite],
    tyyppi: Koodistokoodiviite,
    tutkintonimike: Option[List[Koodistokoodiviite]],
    alkamispäivä: Option[java.time.LocalDate],
    osaamisenHankkimistapa: Option[List[MigriOsaamisenHankkimistapajakso]],
    theoryOfKnowledge: Option[IBTheoryOfKnowledgeSuoritus],
    extendedEssay: Option[IBExtendedEssaySuoritus],
    creativityActionService: Option[IBCASSuoritus],
    oppimäärä: Option[Koodistokoodiviite],
    suoritettuErityisenäTutkintona: Option[Boolean],
    luokka: Option[String],
    pakollisetKokeetSuoritettu: Option[Boolean],
    osasuoritukset: Option[List[OsasuorituksenKentät]],
    luokittelu: Option[List[Koodistokoodiviite]]
  )

  private case class OsasuorituksenKentät(
    koulutusmoduuli: Koulutusmoduuli,
    arviointi: Option[List[MigriArviointi]],
    tyyppi: Koodistokoodiviite,
    tutkinnonOsanRyhmä: Option[Koodistokoodiviite],
    tutkinto: Option[MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli],
    tunnustettu: Option[MigriOsaamisenTunnustaminen],
    lisätiedot: Option[List[AmmatillisenTutkinnonOsanLisätieto]], //vain jos lisätiedoissta löytyy koodiarvo "mukautettu"
    osasuoritukset: Option[List[OsasuorituksenOsasuorituksenKentät]],
    suoritettuErityisenäTutkintona: Option[Boolean],
    luokittelu: Option[List[Koodistokoodiviite]]
  )

  private case class OsasuorituksenOsasuorituksenKentät(
    koulutusmoduuli: Koulutusmoduuli,
    arviointi: Option[List[MigriArviointi]],
    tyyppi: Koodistokoodiviite,
    tunnustettu: Option[MigriOsaamisenTunnustaminen],
    lisätiedot: Option[List[AmmatillisenTutkinnonOsanLisätieto]] //vain jos lisätiedoissta löytyy koodiarvo "mukautettu"
  )
}
