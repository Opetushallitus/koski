package fi.oph.scalaschema

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class TitleTest extends AnyFreeSpec with Matchers {
  "Title from a class or property name" - {
    "splits words at capitals" in {
      Schema.titleFromName("AmmatillinenOpiskeluoikeus") should equal("Ammatillinen opiskeluoikeus")
      Schema.titleFromName("arvioituPäivä") should equal("Arvioitu päivä")
      Schema.titleFromName("ImplA") should equal("Impl a")
    }
    "keeps a run of capitals as one abbreviation" in {
      Schema.titleFromName("MigriDIAOpiskeluoikeus") should equal("Migri DIA opiskeluoikeus")
      Schema.titleFromName("DIAOpiskeluoikeudenTila") should equal("DIA opiskeluoikeuden tila")
      Schema.titleFromName("InternationalSchoolIBOppiaineenArviointi") should equal("International school IB oppiaineen arviointi")
      Schema.titleFromName("KelaIB") should equal("Kela IB")
    }
    "keeps digits and turns an underscore into a hyphen" in {
      Schema.titleFromName("LukionOppiaine2015") should equal("Lukion oppiaine2015")
      Schema.titleFromName("Foo_Bar") should equal("Foo-bar")
    }
  }
}
