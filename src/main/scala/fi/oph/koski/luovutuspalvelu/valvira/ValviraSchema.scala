package fi.oph.koski.luovutuspalvelu.valvira

import java.time.{LocalDate, LocalDateTime}

import fi.oph.koski.schema.{Koodistokoodiviite, KoskiSchema, LocalizedString}
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue

object ValviraSchema {
  lazy val schemaJson: JValue = SchemaToJson.toJsonSchema(KoskiSchema.createSchema(classOf[ValviraOppija]).asInstanceOf[ClassSchema])
}

object ValviraOppija {
  def apply(hetu: String, opiskeluoikeudet: List[ValviraOpiskeluoikeus]): ValviraOppija = {
    new ValviraOppija(ValviraHenkilo(hetu), opiskeluoikeudet)
  }
}

case class ValviraOppija(
  henkilö: ValviraHenkilo,
  opiskeluoikeudet: List[ValviraOpiskeluoikeus]
)

case class ValviraHenkilo(hetu: String)

case class ValviraOpiskeluoikeus(
  versionumero: Int,
  aikaleima: LocalDateTime,
  oppilaitos: ValviraOppilaitos,
  tila: ValviraOpiskeluoikeusjaksot,
  suoritukset: List[ValviraAmmatillisenTutkinnonSuoritus],
  alkamispäivä: LocalDate,
  päättymispäivä: Option[LocalDate]
)

case class ValviraOpiskeluoikeusjaksot(opiskeluoikeusjaksot: List[ValviraOpiskeluoikeusjakso])

case class ValviraOppilaitos(
  oid: String,
  oppilaitosnumero: Option[Koodistokoodiviite],
  nimi: Option[LocalizedString]
)

case class ValviraOpiskeluoikeusjakso(
  alku: LocalDate,
  tila: Koodistokoodiviite
)

case class ValviraAmmatillisenTutkinnonSuoritus(
  koulutusmoduuli: ValviraKoulutusmoduuli,
  tutkintonimike: Option[List[Koodistokoodiviite]],
  alkamispäivä: Option[LocalDate],
  vahvistus: Option[ValviraVahvistus]
)

case class ValviraKoulutusmoduuli(
  tunniste: Koodistokoodiviite,
  perusteenDiaarinumero: String,
  perusteenNimi: Option[LocalizedString],
  koulutustyyppi: Koodistokoodiviite
)

case class ValviraVahvistus(
  päivä: LocalDate
)
