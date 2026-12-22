package fi.oph.koski.todistus.yleinenkielitutkinto

import fi.oph.koski.schema.KielitutkinnonOpiskeluoikeus
import fi.oph.koski.todistus.pdfgenerator.TodistusData

import scala.jdk.CollectionConverters._

case class YleinenKielitutkintoTodistusData(
  templateName: String,
  oppijaNimi: String,
  oppijaSyntymäaika: String,
  tutkinnonNimi: String,
  suorituksetJaArvosanat: List[YleinenKielitutkintoSuoritusJaArvosana],
  tasonArvosanarajat: String,
  taitotasokuvaukset: Map[Int, String],
  järjestäjäNimi: String,
  allekirjoitusPäivämäärä: String,
  oidTunniste: String,
  vahvistusViimeinenPäivämäärä: String,
  siistittyOo: KielitutkinnonOpiskeluoikeus
 ) extends TodistusData {

  def toTemplateVariables: Map[String, Object] = Map[String, Object](
    "oppijaNimi" -> oppijaNimi,
    "oppijaSyntymäaika" -> oppijaSyntymäaika,
    "tutkinnonNimi" -> tutkinnonNimi,
    "suorituksetJaArvosanat" -> suorituksetJaArvosanat.asJava,
    "tasonArvosanarajat" -> tasonArvosanarajat,
    "järjestäjäNimi" -> järjestäjäNimi,
    "allekirjoitusPäivämäärä" -> allekirjoitusPäivämäärä,
    "oidTunniste" -> oidTunniste,
    "vahvistusViimeinenPäivämäärä" -> vahvistusViimeinenPäivämäärä
  ) ++ taitotasokuvaukset.map { case (taso, kuvaus) => s"taitotasokuvaus$taso" -> kuvaus }
}

object YleinenKielitutkintoTodistusData {
  val taitotasot: Seq[Int] = 1 to 6
}

case class YleinenKielitutkintoSuoritusJaArvosana(
  suoritus: String,
  arvosana: String
)
