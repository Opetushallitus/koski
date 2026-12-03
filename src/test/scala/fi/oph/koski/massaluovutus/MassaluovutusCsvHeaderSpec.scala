package fi.oph.koski.massaluovutus

import fi.oph.koski.massaluovutus.organisaationopiskeluoikeudet.CsvResultFile
import fi.oph.koski.raportointikanta._
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import scala.reflect.runtime.universe._

// CsvStream ja CsvRecord muodostavat otsikkorivin luokan kentistä (getDeclaredFields) ja arvot
// productIteratorista. Jos riviluokkaan lisätään val tai lazy val, otsikko ja arvot menevät ristiin.
class MassaluovutusCsvHeaderSpec extends AnyFreeSpec with Matchers {
  private def kentät[T: TypeTag]: List[String] =
    typeOf[T].decls.collectFirst { case m: MethodSymbol if m.isPrimaryConstructor => m }.get
      .paramLists.head.map(_.name.decodedName.toString)

  private def tarkista[T <: Product : TypeTag](luokka: Class[T]): Unit =
    luokka.getDeclaredFields.map(_.getName).toList shouldBe kentät[T]

  "Raportointikannan muotoisten csv-tiedostojen otsikkorivi vastaa rivien arvoja" in {
    tarkista(classOf[ROpiskeluoikeusRow])
    tarkista(classOf[RPäätasonSuoritusRow])
    tarkista(classOf[ROsasuoritusRow])
    tarkista(classOf[ROpiskeluoikeusAikajaksoRow])
    tarkista(classOf[EsiopetusOpiskeluoikeusAikajaksoRow])
    tarkista(classOf[RMitätöityOpiskeluoikeusRow])
  }

  "Jokainen tulostiedosto on tarkistettu" in {
    // Lisää uuden tiedoston riviluokka yllä olevaan testiin
    CsvResultFile.values.size shouldBe 6
  }
}
