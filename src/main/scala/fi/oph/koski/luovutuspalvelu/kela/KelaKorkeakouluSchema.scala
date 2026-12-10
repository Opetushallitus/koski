package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.schema
import fi.oph.koski.koskiuser.Rooli
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.{Description, Title}

import java.time.LocalDate

object KelaKorkeakoulunOpiskeluoikeus {
  def fromKoskiSchema(kk: schema.KorkeakoulunOpiskeluoikeus) = KelaKorkeakoulunOpiskeluoikeus(
    lähdejärjestelmänId = kk.lähdejärjestelmänId.flatMap(_.id),
    oppilaitos = kk.oppilaitos.map(oppilaitos),
    koulutustoimija = kk.koulutustoimija.map(kt =>
      KelaKoulutustoimija(
        kt.oid,
        kt.nimi,
        kt.yTunnus,
        kt.kotipaikka.map(KelaKoodistokoodiviite.fromKoskiSchema)
      )
    ),
    päättymispäivä = kk.päättymispäivä,
    tila = KelaKorkeakoulunOpiskeluoikeudenTila(
      kk.tila.opiskeluoikeusjaksot.map(oj =>
        KelaKorkeakoulunOpiskeluoikeusjakso(oj.alku, KelaKoodistokoodiviite.fromKoskiSchema(oj.tila))
      )
    ),
    lisätiedot = kk.lisätiedot.map(lisätiedot),
    suoritukset = kk.suoritukset.map(suoritus),
    luokittelu = kk.luokittelu.map(_.map(KelaKoodistokoodiviite.fromKoskiSchema)),
    tyyppi = kk.tyyppi
  )

  private def lisätiedot(l: schema.KorkeakoulunOpiskeluoikeudenLisätiedot) = KelaKorkeakoulunOpiskeluoikeudenLisätiedot(
    virtaOpiskeluoikeudenTyyppi = l.virtaOpiskeluoikeudenTyyppi.map(KelaKoodistokoodiviite.fromKoskiSchema),
    lukukausiIlmoittautuminen = l.lukukausiIlmoittautuminen.map(li =>
      KelaKorkeakoulunLukukausiIlmoittautuminen(
        li.ilmoittautumisjaksot.map(j =>
          KelaKorkeakoulunLukukausiIlmoittautumisjakso(
            alku = j.alku,
            loppu = j.loppu,
            tila = KelaKoodistokoodiviite.fromKoskiSchema(j.tila),
            ilmoittautumispäivä = j.ilmoittautumispäivä
          )
        )
      )
    ),
    koulutuskuntaJaksot = l.koulutuskuntaJaksot.map(j =>
      KelaKorkeakoulunKoulutuskuntaJakso(j.alku, j.loppu, KelaKoodistokoodiviite.fromKoskiSchema(j.koulutuskunta))
    ),
    rahoituslähdeJaksot = l.rahoituslähdeJaksot.map(_.map(j =>
      KelaKorkeakoulunRahoituslähdeJakso(j.alku, j.loppu, KelaKoodistokoodiviite.fromKoskiSchema(j.rahoituslähde))
    )),
    liikkuvuusjaksot = l.liikkuvuusjaksot.map(_.map(j =>
      KelaKorkeakoulunLiikkuvuusjakso(
        alku = j.alku,
        loppu = j.loppu,
        suunta = KelaKoodistokoodiviite.fromKoskiSchema(j.suunta),
        maa = KelaKoodistokoodiviite.fromKoskiSchema(j.maa),
        tyyppi = KelaKoodistokoodiviite.fromKoskiSchema(j.tyyppi),
        liikkuvuusohjelma = KelaKoodistokoodiviite.fromKoskiSchema(j.liikkuvuusohjelma),
        luokittelu = j.luokittelu.map(_.map(KelaKoodistokoodiviite.fromKoskiSchema))
      )
    )),
    siirtoOpiskelija = l.siirtoOpiskelija.map(s =>
      KelaKorkeakoulunSiirtoOpiskelija(s.siirtoPäivä, s.lähdeOrganisaatio.map(oppilaitos))
    ),
    koulutusala = l.koulutusala.map(koulutusala)
  )

  private def suoritus(s: schema.KorkeakouluSuoritus): KelaKorkeakoulunPäätasonSuoritus = s match {
    case t: schema.KorkeakoulututkinnonSuoritus => KelaKorkeakoulututkinnonSuoritus(
      koulutusmoduuli = KelaKorkeakoulututkinto(
        tunniste = KelaKoodistokoodiviite.fromKoskiSchema(t.koulutusmoduuli.tunniste),
        koulutustyyppi = t.koulutusmoduuli.koulutustyyppi.map(KelaKoodistokoodiviite.fromKoskiSchema),
        virtaNimi = t.koulutusmoduuli.virtaNimi,
        koulutusala = t.koulutusmoduuli.koulutusala.map(koulutusala)
      ),
      toimipiste = toimipiste(t.toimipiste),
      arviointi = t.arviointi.map(_.map(arviointi)),
      vahvistus = t.vahvistus.map(v => KelaVahvistus(v.päivä)),
      osasuoritukset = t.osasuoritukset.map(_.map(osasuoritus)),
      hyväksilukupäivä = t.hyväksilukupäivä,
      lisätieto = t.lisätieto,
      vaadittuLaajuus = t.vaadittuLaajuus.map(laajuus),
      liittyvätOpiskeluoikeudet = t.liittyvätOpiskeluoikeudet.map(_.map(liittyväOpiskeluoikeus)),
      tyyppi = t.tyyppi
    )
    case o: schema.KorkeakoulunOpintojaksonSuoritus => KelaKorkeakoulunOpintojaksonSuoritus(
      koulutusmoduuli = opintojakso(o.koulutusmoduuli),
      toimipiste = toimipiste(o.toimipiste),
      arviointi = o.arviointi.map(_.map(arviointi)),
      vahvistus = o.vahvistus.map(v => KelaVahvistus(v.päivä)),
      osasuoritukset = o.osasuoritukset.map(_.map(osasuoritus)),
      luokittelu = o.luokittelu.map(_.map(KelaKoodistokoodiviite.fromKoskiSchema)),
      hyväksilukupäivä = o.hyväksilukupäivä,
      opinnäytetyö = o.opinnäytetyö,
      laji = o.laji.map(KelaKoodistokoodiviite.fromKoskiSchema),
      lähdeorganisaatio = o.lähdeorganisaatio.map(lähdeorganisaatio),
      lisätieto = o.lisätieto,
      tyyppi = o.tyyppi
    )
    case m: schema.MuuKorkeakoulunSuoritus => KelaMuuKorkeakoulunSuoritus(
      koulutusmoduuli = KelaMuuKorkeakoulunOpinto(
        tunniste = KelaKoodistokoodiviite.fromKoskiSchema(m.koulutusmoduuli.tunniste),
        nimi = m.koulutusmoduuli.nimi,
        laajuus = m.koulutusmoduuli.laajuus.map(laajuus)
      ),
      toimipiste = toimipiste(m.toimipiste),
      vahvistus = m.vahvistus.map(v => KelaVahvistus(v.päivä)),
      osasuoritukset = m.osasuoritukset.map(_.map(osasuoritus)),
      vaadittuLaajuus = m.vaadittuLaajuus.map(laajuus),
      tyyppi = m.tyyppi
    )
  }

  private def osasuoritus(o: schema.KorkeakoulunOpintojaksonSuoritus): KelaKorkeakoulunOpintojaksonOsasuoritus =
    KelaKorkeakoulunOpintojaksonOsasuoritus(
      koulutusmoduuli = opintojakso(o.koulutusmoduuli),
      toimipiste = toimipiste(o.toimipiste),
      arviointi = o.arviointi.map(_.map(arviointi)),
      vahvistus = o.vahvistus.map(v => KelaVahvistus(v.päivä)),
      osasuoritukset = o.osasuoritukset.map(_.map(osasuoritus)),
      luokittelu = o.luokittelu.map(_.map(KelaKoodistokoodiviite.fromKoskiSchema)),
      hyväksilukupäivä = o.hyväksilukupäivä,
      opinnäytetyö = o.opinnäytetyö,
      laji = o.laji.map(KelaKoodistokoodiviite.fromKoskiSchema),
      lähdeorganisaatio = o.lähdeorganisaatio.map(lähdeorganisaatio),
      lisätieto = o.lisätieto,
      tyyppi = o.tyyppi
    )

  private def arviointi(a: schema.KorkeakoulunArviointi) =
    KelaKorkeakoulunArviointi(hyväksytty = a.hyväksytty, päivä = a.päivä)

  private def opintojakso(k: schema.KorkeakoulunOpintojakso) = KelaKorkeakoulunOpintojakso(
    tunniste = KelaPaikallinenKoodiviite(k.tunniste.koodiarvo, Some(k.tunniste.nimi), k.tunniste.koodistoUri),
    nimi = k.nimi,
    laajuus = k.laajuus.map(laajuus),
    koulutusala = k.koulutusala.map(koulutusala)
  )

  private def lähdeorganisaatio(l: schema.KorkeakoulunLähdeorganisaatio) = KelaKorkeakoulunLähdeorganisaatio(
    koodi = l.koodi,
    oppilaitos = l.oppilaitos.map(oppilaitos)
  )

  private def liittyväOpiskeluoikeus(lo: schema.LiittyväOpiskeluoikeus) = KelaLiittyväOpiskeluoikeus(
    lähdejärjestelmänId = lo.lähdejärjestelmänId,
    oppilaitos = lo.oppilaitos.map(oppilaitos),
    tyyppi = lo.tyyppi.map(KelaKoodistokoodiviite.fromKoskiSchema)
  )

  private def koulutusala(k: schema.KorkeakoulunKoulutusala) = KelaKorkeakoulunKoulutusala(
    opintoala1995 = k.opintoala1995.map(KelaKoodistokoodiviite.fromKoskiSchema),
    okmOhjausala = k.okmOhjausala.map(KelaKoodistokoodiviite.fromKoskiSchema),
    koulutusala2002 = k.koulutusala2002.map(KelaKoodistokoodiviite.fromKoskiSchema),
    osuus = k.osuus
  )

  private def laajuus(l: schema.Laajuus) =
    KelaLaajuus(l.arvo, KelaKoodistokoodiviite.fromKoskiSchema(l.yksikkö))

  private def oppilaitos(o: schema.Oppilaitos) = KelaOppilaitos(
    o.oid,
    o.oppilaitosnumero.map(KelaKoodistokoodiviite.fromKoskiSchema),
    o.nimi,
    o.kotipaikka.map(KelaKoodistokoodiviite.fromKoskiSchema)
  )

  private def toimipiste(o: schema.Oppilaitos) =
    KelaToimipiste(o.oid, o.nimi, o.kotipaikka.map(KelaKoodistokoodiviite.fromKoskiSchema))
}

@Title("Korkeakoulun opiskeluoikeus")
@Description("Korkeakoulun opiskeluoikeus. Tiedot haetaan Virrasta, eikä niitä tallenneta Koskeen. Eivät siirry Kelalle toistaiseksi.")
case class KelaKorkeakoulunOpiskeluoikeus(
  @Description("Opiskeluoikeuden tunniste Virrassa. Korkeakoulun opiskeluoikeudella ei ole Koski-oidia, joten tämä on ainoa yksilöivä tunniste.")
  lähdejärjestelmänId: Option[String],
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija],
  override val päättymispäivä: Option[LocalDate],
  tila: KelaKorkeakoulunOpiskeluoikeudenTila,
  lisätiedot: Option[KelaKorkeakoulunOpiskeluoikeudenLisätiedot],
  suoritukset: List[KelaKorkeakoulunPäätasonSuoritus],
  @Title("Opiskeluoikeuden luokittelu")
  @KoodistoUri("virtaopiskeluoikeudenluokittelu")
  luokittelu: Option[List[KelaKoodistokoodiviite]],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.korkeakoulutus.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
) extends KelaOpiskeluoikeus {
  override def oid = None
  override def versionumero = None
  override def aikaleima = None
  override def arvioituPäättymispäivä = None
  override def sisältyyOpiskeluoikeuteen = None
  override def organisaatioHistoria = None
  override def organisaatiohistoria = None

  override def withHyväksyntämerkinnälläKorvattuArvosana: KelaOpiskeluoikeus = this
  override def withOrganisaatiohistoria: KelaOpiskeluoikeus = this
}

case class KelaKorkeakoulunOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[KelaKorkeakoulunOpiskeluoikeusjakso]
) extends KelaOpiskeluoikeudenTilaTrait

case class KelaKorkeakoulunOpiskeluoikeusjakso(
  alku: LocalDate,
  tila: KelaKoodistokoodiviite
) extends KelaOpiskeluoikeusjaksoTrait {
  override def opiskeluoikeusPäättynyt: Boolean =
    schema.Opiskeluoikeus.OpiskeluoikeudenPäättymistila.korkeakoulu(tila.koodiarvo)
}

@Title("Korkeakoulun opiskeluoikeuden lisätiedot")
case class KelaKorkeakoulunOpiskeluoikeudenLisätiedot(
  @Title("Korkeakoulun opiskeluoikeuden tyyppi")
  @KoodistoUri("virtaopiskeluoikeudentyyppi")
  virtaOpiskeluoikeudenTyyppi: Option[KelaKoodistokoodiviite],
  lukukausiIlmoittautuminen: Option[KelaKorkeakoulunLukukausiIlmoittautuminen],
  @Title("Koulutuskunnat")
  koulutuskuntaJaksot: List[KelaKorkeakoulunKoulutuskuntaJakso] = Nil,
  @Title("Rahoituslähteet")
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  rahoituslähdeJaksot: Option[List[KelaKorkeakoulunRahoituslähdeJakso]],
  @Title("Liikkuvuusjaksot")
  liikkuvuusjaksot: Option[List[KelaKorkeakoulunLiikkuvuusjakso]],
  siirtoOpiskelija: Option[KelaKorkeakoulunSiirtoOpiskelija],
  koulutusala: Option[KelaKorkeakoulunKoulutusala]
) extends KelaOpiskeluoikeudenLisätiedot

case class KelaKorkeakoulunLukukausiIlmoittautuminen(
  ilmoittautumisjaksot: List[KelaKorkeakoulunLukukausiIlmoittautumisjakso]
)

case class KelaKorkeakoulunLukukausiIlmoittautumisjakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  @KoodistoUri("virtalukukausiilmtila")
  tila: KelaKoodistokoodiviite,
  @Description("Päivämäärä, jolloin ilmoittautuminen on tehty")
  ilmoittautumispäivä: Option[LocalDate]
) extends KelaJakso

case class KelaKorkeakoulunKoulutuskuntaJakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  @KoodistoUri("kunta")
  koulutuskunta: KelaKoodistokoodiviite
) extends KelaJakso

case class KelaKorkeakoulunRahoituslähdeJakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  @KoodistoUri("virtarahoituslahde")
  rahoituslähde: KelaKoodistokoodiviite
) extends KelaJakso

case class KelaKorkeakoulunLiikkuvuusjakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  @KoodistoUri("virtaliikkuvuudensuunta")
  suunta: KelaKoodistokoodiviite,
  @KoodistoUri("maatjavaltiot2")
  maa: KelaKoodistokoodiviite,
  @KoodistoUri("virtaliikkuvuudentyyppi")
  tyyppi: KelaKoodistokoodiviite,
  @KoodistoUri("virtaliikkuvuusohjelma")
  liikkuvuusohjelma: KelaKoodistokoodiviite,
  @KoodistoUri("liikkuvuudenluokittelu")
  luokittelu: Option[List[KelaKoodistokoodiviite]]
) extends KelaJakso

case class KelaKorkeakoulunSiirtoOpiskelija(
  siirtoPäivä: LocalDate,
  lähdeOrganisaatio: Option[KelaOppilaitos]
)

@Description("Koulutusala Virran luokituksen mukaan")
case class KelaKorkeakoulunKoulutusala(
  @KoodistoUri("opintoalaoph1995")
  opintoala1995: Option[KelaKoodistokoodiviite],
  @KoodistoUri("okmohjauksenala")
  okmOhjausala: Option[KelaKoodistokoodiviite],
  @KoodistoUri("koulutusalaoph2002")
  koulutusala2002: Option[KelaKoodistokoodiviite],
  osuus: Option[Double]
)

@Description("Organisaatio, josta opintosuoritus on hyväksiluettu")
case class KelaKorkeakoulunLähdeorganisaatio(
  @Description("Virran organisaatiokoodi. Yleensä oppilaitosnumero, mutta myös UK (ulkomainen korkeakoulu), UM (ulkomainen muu oppilaitos) tai 99 (muu oppilaitos).")
  koodi: String,
  oppilaitos: Option[KelaOppilaitos]
)

@Description("Opiskeluoikeus, johon tämä opiskeluoikeus antaa mahdollisuuden jatkaa")
case class KelaLiittyväOpiskeluoikeus(
  @Description("Liittyvän opiskeluoikeuden lähdejärjestelmän id, sama tunniste jolla se esiintyy tässä vastauksessa")
  lähdejärjestelmänId: String,
  oppilaitos: Option[KelaOppilaitos],
  @KoodistoUri("virtaopiskeluoikeudentyyppi")
  tyyppi: Option[KelaKoodistokoodiviite]
)

trait KelaKorkeakoulunPäätasonSuoritus extends KelaSuoritus {
  def toimipiste: KelaToimipiste
  def vahvistus: Option[KelaVahvistus]
  override def withHyväksyntämerkinnälläKorvattuArvosana: KelaSuoritus = this
}

@Title("Korkeakoulututkinnon suoritus")
case class KelaKorkeakoulututkinnonSuoritus(
  koulutusmoduuli: KelaKorkeakoulututkinto,
  toimipiste: KelaToimipiste,
  arviointi: Option[List[KelaKorkeakoulunArviointi]],
  vahvistus: Option[KelaVahvistus],
  @Title("Opintojaksot")
  osasuoritukset: Option[List[KelaKorkeakoulunOpintojaksonOsasuoritus]],
  @Description("Päivämäärä, jolloin suoritus on hyväksiluettu")
  hyväksilukupäivä: Option[LocalDate],
  @Description("Opintosuorituksen julkinen lisätieto")
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  lisätieto: Option[schema.LocalizedString],
  @Description("Tutkinnon tai opintojen vaadittu laajuus")
  vaadittuLaajuus: Option[KelaLaajuus],
  liittyvätOpiskeluoikeudet: Option[List[KelaLiittyväOpiskeluoikeus]],
  @KoodistoKoodiarvo("korkeakoulututkinto")
  tyyppi: schema.Koodistokoodiviite
) extends KelaKorkeakoulunPäätasonSuoritus

@Title("Korkeakoulun opintojakson suoritus")
case class KelaKorkeakoulunOpintojaksonSuoritus(
  koulutusmoduuli: KelaKorkeakoulunOpintojakso,
  toimipiste: KelaToimipiste,
  arviointi: Option[List[KelaKorkeakoulunArviointi]],
  vahvistus: Option[KelaVahvistus],
  @Title("Sisältyvät opintojaksot")
  osasuoritukset: Option[List[KelaKorkeakoulunOpintojaksonOsasuoritus]],
  @KoodistoUri("virtaopsuorluokittelu")
  luokittelu: Option[List[KelaKoodistokoodiviite]],
  @Description("Päivämäärä, jolloin suoritus on hyväksiluettu")
  hyväksilukupäivä: Option[LocalDate],
  @Description("Tieto siitä, onko opintosuoritus opinnäytetyö")
  opinnäytetyö: Option[Boolean],
  @Description("Virran opintosuorituksen laji. Arvolla 3 (ei huomioitava) merkitty suoritus on väliaikainen kirjaus, jonka laajuus sisältyy jo ylemmän tason suoritukseen.")
  @KoodistoUri("virtaopintosuorituksenlaji")
  laji: Option[KelaKoodistokoodiviite],
  lähdeorganisaatio: Option[KelaKorkeakoulunLähdeorganisaatio],
  @Description("Opintosuorituksen julkinen lisätieto")
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  lisätieto: Option[schema.LocalizedString],
  @KoodistoKoodiarvo("korkeakoulunopintojakso")
  tyyppi: schema.Koodistokoodiviite
) extends KelaKorkeakoulunPäätasonSuoritus

@Title("Muu korkeakoulun suoritus")
case class KelaMuuKorkeakoulunSuoritus(
  koulutusmoduuli: KelaMuuKorkeakoulunOpinto,
  toimipiste: KelaToimipiste,
  vahvistus: Option[KelaVahvistus],
  osasuoritukset: Option[List[KelaKorkeakoulunOpintojaksonOsasuoritus]],
  @Description("Tutkinnon tai opintojen vaadittu laajuus")
  vaadittuLaajuus: Option[KelaLaajuus],
  @KoodistoKoodiarvo("muukorkeakoulunsuoritus")
  tyyppi: schema.Koodistokoodiviite
) extends KelaKorkeakoulunPäätasonSuoritus

@Title("Korkeakoulun opintojakson osasuoritus")
case class KelaKorkeakoulunOpintojaksonOsasuoritus(
  koulutusmoduuli: KelaKorkeakoulunOpintojakso,
  toimipiste: KelaToimipiste,
  arviointi: Option[List[KelaKorkeakoulunArviointi]],
  vahvistus: Option[KelaVahvistus],
  @Title("Sisältyvät opintojaksot")
  osasuoritukset: Option[List[KelaKorkeakoulunOpintojaksonOsasuoritus]],
  @KoodistoUri("virtaopsuorluokittelu")
  luokittelu: Option[List[KelaKoodistokoodiviite]],
  @Description("Päivämäärä, jolloin suoritus on hyväksiluettu")
  hyväksilukupäivä: Option[LocalDate],
  @Description("Tieto siitä, onko opintosuoritus opinnäytetyö")
  opinnäytetyö: Option[Boolean],
  @Description("Virran opintosuorituksen laji. Arvolla 3 (ei huomioitava) merkitty suoritus on väliaikainen kirjaus, jonka laajuus sisältyy jo ylemmän tason suoritukseen.")
  @KoodistoUri("virtaopintosuorituksenlaji")
  laji: Option[KelaKoodistokoodiviite],
  lähdeorganisaatio: Option[KelaKorkeakoulunLähdeorganisaatio],
  @Description("Opintosuorituksen julkinen lisätieto")
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  lisätieto: Option[schema.LocalizedString],
  @KoodistoKoodiarvo("korkeakoulunopintojakso")
  tyyppi: schema.Koodistokoodiviite
) extends KelaOsasuoritus {
  override def withHyväksyntämerkinnälläKorvattuArvosana: KelaOsasuoritus = this
}

@Title("Korkeakoulun arviointi")
case class KelaKorkeakoulunArviointi(
  @Description("Korkeakoulun suorituksilla aina true. Virran tiedoista ei tunnisteta hylättyjä arvosanoja.")
  hyväksytty: Boolean,
  päivä: LocalDate
)

@Description("Korkeakoulututkinnon tunnistetiedot")
case class KelaKorkeakoulututkinto(
  @KoodistoUri("koulutus")
  tunniste: KelaKoodistokoodiviite,
  koulutustyyppi: Option[KelaKoodistokoodiviite],
  @Description("Tutkinnon nimi sellaisena kuin se Virrassa on")
  virtaNimi: Option[schema.LocalizedString],
  koulutusala: Option[KelaKorkeakoulunKoulutusala]
) extends KelaSuorituksenKoulutusmoduuli

@Description("Korkeakoulun opintojakson tunnistetiedot")
case class KelaKorkeakoulunOpintojakso(
  tunniste: KelaPaikallinenKoodiviite,
  nimi: schema.LocalizedString,
  laajuus: Option[KelaLaajuus],
  koulutusala: Option[KelaKorkeakoulunKoulutusala]
) extends KelaSuorituksenKoulutusmoduuli with KelaOsasuorituksenKoulutusmoduuli

@Description("Muun korkeakoulun opinnon tunnistetiedot")
case class KelaMuuKorkeakoulunOpinto(
  @Title("Opiskeluoikeuden tyyppi")
  @KoodistoUri("virtaopiskeluoikeudentyyppi")
  tunniste: KelaKoodistokoodiviite,
  nimi: schema.LocalizedString,
  laajuus: Option[KelaLaajuus]
) extends KelaSuorituksenKoulutusmoduuli
