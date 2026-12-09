package fi.oph.koski.editor

import fi.oph.koski.TestEnvironment
import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.fixture.AmmatillinenOpiskeluoikeusTestData
import fi.oph.koski.koodisto.KoodistoViitePalvelu
import fi.oph.koski.koskiuser.{KoskiMockUser, KoskiSpecificSession, KäyttöoikeusRepository, MockUsers, Rooli}
import fi.oph.koski.localization.LocalizationRepository
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema.annotation.SensitiveData
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class EditorModelBuilderSpec extends AnyFreeSpec with TestEnvironment with Matchers {
  val application = KoskiApplication.apply
  implicit val koodisto: KoodistoViitePalvelu = application.koodistoViitePalvelu
  implicit val localizations: LocalizationRepository = application.koskiLocalizationRepository
  implicit val käyttöoikeusRepository: KäyttöoikeusRepository = application.käyttöoikeusRepository


  "Sensitive data" - {
    "with LUOTTAMUKSELLINEN_KAIKKI_TIEDOT role" - {
      "data is shown" in {
        implicit val user = MockUsers.kalle.toKoskiSpecificSession(käyttöoikeusRepository)
        val editorModel = EditorModelBuilder.buildModel(EditorSchema.deserializationContext, TestClass("sensitive", "public"), true).asInstanceOf[ObjectModel]
        editorModel.properties.find(p => p.key == "sensitive") shouldBe defined
      }
    }
    "without LUOTTAMUKSELLINEN_KAIKKI_TIEDOT role" - {
      "data is hidden" in {
        implicit val user = MockUsers.tallentajaEiLuottamuksellinen.toKoskiSpecificSession(käyttöoikeusRepository)
        val editorModel = EditorModelBuilder.buildModel(EditorSchema.deserializationContext, TestClass("sensitive", "public"), true).asInstanceOf[ObjectModel]
        editorModel.properties.find(p => p.key == "sensitive") shouldBe empty
      }
    }
    "with LUOTTAMUKSELLINEN_KAIKKI_TIEDOT role in the opiskeluoikeus organisation" - {
      "data is shown and the opiskeluoikeus is editable" in {
        val opiskeluoikeus = opiskeluoikeusModel(MockUsers.helsinkiTallentaja)
        lisätietokenttä(opiskeluoikeus, "vankilaopetuksessa") shouldBe defined
        opiskeluoikeus.editable shouldBe true
      }
    }
    "with LUOTTAMUKSELLINEN_KAIKKI_TIEDOT role only in another organisation" - {
      "data is hidden and the opiskeluoikeus is not editable" in {
        val opiskeluoikeus = opiskeluoikeusModel(MockUsers.helsinkiIlmanLuottamuksellisiaTietoja)
        lisätietokenttä(opiskeluoikeus, "vankilaopetuksessa") shouldBe empty
        opiskeluoikeus.editable shouldBe false
      }
    }
  }

  private def opiskeluoikeusModel(user: KoskiMockUser): ObjectModel = {
    implicit val session: KoskiSpecificSession = user.toKoskiSpecificSession(käyttöoikeusRepository)
    val opiskeluoikeus = AmmatillinenOpiskeluoikeusTestData.opiskeluoikeus(MockOrganisaatiot.stadinAmmattiopisto)
    EditorModelBuilder.buildModel(EditorSchema.deserializationContext, opiskeluoikeus, editable = true).asInstanceOf[ObjectModel]
  }

  private def lisätietokenttä(opiskeluoikeus: ObjectModel, kenttä: String): Option[EditorProperty] =
    opiskeluoikeus.properties.find(_.key == "lisätiedot").map(_.model).collect {
      case OptionalModel(Some(lisätiedot: ObjectModel), _, _) => lisätiedot
    }.flatMap(_.properties.find(_.key == kenttä))
}

case class TestClass(
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KAIKKI_TIEDOT))
  sensitive: String,
  public: String
)
