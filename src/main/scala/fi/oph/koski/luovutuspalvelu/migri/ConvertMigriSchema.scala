package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.schema._

// Koskeen tallennetut opiskeluoikeudet luetaan suoraan Migrin skeemaan, joka päättää palautettavat tiedot. Täällä on
// vain se, mitä skeema ei ilmaise: Virran ja YTR:n tiedot, jotka tulevat olioina, ja muutama Migrin poikkeus.
object ConvertMigriSchema {

  def convertHenkilö(henkilö: TäydellisetHenkilötiedot): MigriHenkilo =
    MigriHenkilo(
      oid = henkilö.oid,
      hetu = henkilö.hetu,
      syntymäaika = henkilö.syntymäaika,
      etunimet = henkilö.etunimet,
      sukunimi = henkilö.sukunimi,
      kansalaisuus = henkilö.kansalaisuus
    )

  def convertYki(henkilö: TäydellisetHenkilötiedot, opiskeluoikeudet: Seq[Opiskeluoikeus]): Option[MigriOppija] = {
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

  def withMigrinPoikkeukset(opiskeluoikeus: MigriOpiskeluoikeus): MigriOpiskeluoikeus = opiskeluoikeus match {
    // Ammatillisen osasuorituksen lisätiedot palautetaan vain, jos niissä on mukautettu arviointi.
    case oo: MigriAmmatillinenOpiskeluoikeus =>
      oo.copy(suoritukset = oo.suoritukset.map(s => s.copy(osasuoritukset = s.osasuoritukset.map(_.map(o => o.copy(
        lisätiedot = vainMukautettu(o.lisätiedot),
        osasuoritukset = o.osasuoritukset.map(_.map(oo => oo.copy(lisätiedot = vainMukautettu(oo.lisätiedot))))
      ))))))
    // Kosken Extended Essayn laajuus on sen aineen laajuus.
    case oo: MigriIBOpiskeluoikeus =>
      oo.copy(suoritukset = oo.suoritukset.map(s => s.copy(osasuoritukset = s.osasuoritukset.map(_.map(o =>
        o.copy(koulutusmoduuli = o.koulutusmoduuli.copy(
          laajuus = o.koulutusmoduuli.laajuus.orElse(o.koulutusmoduuli.aine.flatMap(_.getLaajuus))
        ))
      )))))
    case oo => oo
  }

  private def vainMukautettu(lisätiedot: Option[List[AmmatillisenTutkinnonOsanLisätieto]]) =
    lisätiedot.filter(_.exists(_.tunniste.koodiarvo == "mukautettu"))

  def fromKoskiSchema(oo: YlioppilastutkinnonOpiskeluoikeus): MigriOpiskeluoikeus =
    MigriYlioppilastutkinnonOpiskeluoikeus(
      oid = oo.oid,
      aikaleima = oo.aikaleima,
      oppilaitos = oppilaitos(oo),
      tila = tila(oo),
      alkamispäivä = oo.alkamispäivä,
      päättymispäivä = oo.päättymispäivä,
      tyyppi = oo.tyyppi,
      suoritukset = oo.suoritukset.map(s => MigriYlioppilastutkinnonSuoritus(
        koulutusmoduuli = MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli(convertKoodiviite(s.koulutusmoduuli.tunniste)),
        vahvistus = vahvistus(s),
        tyyppi = s.tyyppi,
        pakollisetKokeetSuoritettu = Some(s.pakollisetKokeetSuoritettu),
        osasuoritukset = s.osasuoritukset.map(_.map(k => MigriYlioppilastutkinnonOsasuoritus(
          koulutusmoduuli = MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli(convertKoodiviite(k.koulutusmoduuli.tunniste)),
          arviointi = arviointi(k),
          tyyppi = k.tyyppi
        )))
      ))
    )

  def fromKoskiSchema(oo: KorkeakoulunOpiskeluoikeus): MigriOpiskeluoikeus =
    MigriKorkeakoulunOpiskeluoikeus(
      oid = oo.oid,
      oppilaitos = oppilaitos(oo),
      tila = tila(oo),
      arvioituPäättymispäivä = oo.arvioituPäättymispäivä,
      alkamispäivä = oo.alkamispäivä,
      päättymispäivä = oo.päättymispäivä,
      tyyppi = oo.tyyppi,
      lisätiedot = oo.lisätiedot.map(l => MigriKorkeakoulunOpiskeluoikeudenLisätiedot(
        virtaOpiskeluoikeudenTyyppi = l.virtaOpiskeluoikeudenTyyppi,
        lukukausiIlmoittautuminen = l.lukukausiIlmoittautuminen.map(ilmo => MigriLukukausi_Ilmoittautuminen(
          ilmo.ilmoittautumisjaksot.map(jakso => MigriLukukausi_Ilmoittautumisjakso(
            alku = jakso.alku,
            loppu = jakso.loppu,
            tila = jakso.tila,
            maksetutLukuvuosimaksut = jakso.maksetutLukuvuosimaksut.map(maksu =>
              MigriLukuvuosi_IlmoittautumisjaksonLukuvuosiMaksu(maksu.maksettu, maksu.summa, maksu.apuraha)
            )
          ))
        )),
        maksettavatLukuvuosimaksut = l.maksettavatLukuvuosimaksut.map(_.toList),
        rahoituslähdeJaksot = l.rahoituslähdeJaksot
      )),
      suoritukset = oo.suoritukset.collect {
        case s: KorkeakoulunOpintojaksonSuoritus => korkeakoulunSuoritus(s, s.luokittelu)
        case s: KorkeakoulututkinnonSuoritus => korkeakoulunSuoritus(s, None)
        case s: MuuKorkeakoulunSuoritus => korkeakoulunSuoritus(s, None)
      },
      luokittelu = oo.luokittelu
    )

  // Osasuorituksille palautetaan päätason suorituksen luokittelu, ei niiden omaa.
  private def korkeakoulunSuoritus(s: KorkeakouluSuoritus, luokittelu: Option[List[Koodistokoodiviite]]) =
    MigriKorkeakoulunSuoritus(
      koulutusmoduuli = MigriKorkeakoulunSuorituksenKoulutusmoduuli(
        convertKoodiviite(s.koulutusmoduuli.tunniste), s.koulutusmoduuli.nimi, s.koulutusmoduuli.getLaajuus
      ),
      arviointi = arviointi(s),
      vahvistus = vahvistus(s),
      suorituskieli = s.suorituskieli,
      tyyppi = s.tyyppi,
      osasuoritukset = s.osasuoritukset.map(_.map(o => MigriKorkeakoulunOsasuoritus(
        koulutusmoduuli = MigriKorkeakoulunOsasuorituksenKoulutusmoduuli(
          paikallinenTunniste(o.koulutusmoduuli), o.koulutusmoduuli.nimi, o.koulutusmoduuli.getLaajuus
        ),
        arviointi = arviointi(o),
        tyyppi = o.tyyppi,
        osasuoritukset = o.osasuoritukset.map(_.map(oo => MigriKorkeakoulunOsasuorituksenOsasuoritus(
          koulutusmoduuli = MigriKorkeakoulunOsasuorituksenOsasuorituksenKoulutusmoduuli(
            paikallinenTunniste(oo.koulutusmoduuli), oo.koulutusmoduuli.nimi, oo.koulutusmoduuli.getLaajuus
          ),
          arviointi = arviointi(oo),
          tyyppi = oo.tyyppi
        ))),
        luokittelu = luokittelu
      ))),
      luokittelu = luokittelu
    )

  private def oppilaitos(oo: Opiskeluoikeus) = oo.oppilaitos.map(o => MigriOppilaitos(o.nimi))

  private def tila(oo: Opiskeluoikeus) =
    MigriOpiskeluoikeudenTila(oo.tila.opiskeluoikeusjaksot.map(j => MigriOpiskeluoikeusJakso(j.alku, j.tila)))

  private def vahvistus(s: Suoritus) = s.vahvistus.map(v => MigriVahvistus(v.päivä))

  private def arviointi(s: Suoritus) =
    s.arviointi.map(_.map(a => MigriArviointi(convertKoodiviite(a.arvosana), a.hyväksytty, a.arviointipäivä)))

  private def convertKoodiviite(koodiviite: KoodiViite): MigriKoodiviite = koodiviite match {
    case k: Koodistokoodiviite => MigriKoodistokoodiviite(k.koodiarvo, k.nimi, k.lyhytNimi, k.koodistoUri, k.koodistoVersio)
    case p: PaikallinenKoodiviite => MigriPaikallinenKoodi(p.koodiarvo, p.nimi)
  }

  private def paikallinenTunniste(m: Koulutusmoduuli) = m.tunniste match {
    case p: PaikallinenKoodiviite => MigriPaikallinenKoodi(p.koodiarvo, p.nimi)
    case k => throw new IllegalArgumentException(s"Odotettiin paikallista koodia, saatiin ${k.koodiarvo}")
  }
}
