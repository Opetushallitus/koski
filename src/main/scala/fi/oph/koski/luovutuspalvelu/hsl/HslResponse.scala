package fi.oph.koski.luovutuspalvelu.hsl

import fi.oph.koski.henkilo.OppijaHenkilö
import fi.oph.koski.luovutuspalvelu.hsl.opiskeluoikeus._
import fi.oph.koski.schema
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue

import java.time.LocalDate

case class HslResponse(
  henkilö: HslHenkilo,
  opiskeluoikeudet: List[HslOpiskeluoikeus],
  suostumuksenPaattymispaiva: Option[LocalDate]
)

object HslResponse {
  lazy val schemaJson: JValue =
    SchemaToJson.toJsonSchema(schema.KoskiSchema.createSchema(classOf[HslResponse]).asInstanceOf[ClassSchema])
}

case class HslHenkilo(
  oid: String,
  syntymäaika: Option[LocalDate]
)

object HslHenkilo {
  def fromOppija(oppija: OppijaHenkilö): HslHenkilo = HslHenkilo(
    oid = oppija.oid,
    syntymäaika = oppija.syntymäaika
  )
}
