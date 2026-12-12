package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.documentation.Examples
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.schema.{KoskiSchema, OpiskeluoikeudenTyyppi}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

// SdgService lukee tallennetut opiskeluoikeudet suoraan SDG-skeemaan. Jos kaksi luokkaa sopii samaan dataan,
// koko opiskeluoikeuden luku epäonnistuu ja SDG saa 500-vastauksen.
class SdgDeserializationSpec extends AnyFreeSpec with Matchers {
  private val muuntimellaLuettavat = Set(OpiskeluoikeudenTyyppi.korkeakoulutus, OpiskeluoikeudenTyyppi.ylioppilastutkinto).map(_.koodiarvo)

  private val opiskeluoikeudet = for {
    example <- Examples.oppijaExamples
    oo <- example.data.opiskeluoikeudet
    if SdgSchema.schemassaTuetutOpiskeluoikeustyypit.contains(oo.tyyppi.koodiarvo)
    if !muuntimellaLuettavat.contains(oo.tyyppi.koodiarvo)
  } yield example.name -> oo

  private def lue(oo: fi.oph.koski.schema.Opiskeluoikeus) =
    KoskiApplicationForTests.validatingAndResolvingExtractor.extract[SdgOpiskeluoikeus](
      KoskiSchema.lenientDeserializationWithIgnoringNonValidatingListItemsWithoutValidation
    )(JsonSerializer.serializeWithRoot(oo))

  "Jokainen SDG:lle palautettavan tyypin esimerkki luetaan SDG-skeemaan" in {
    opiskeluoikeudet.filter { case (_, oo) => lue(oo).isLeft }.map(_._1) shouldBe empty
  }

  "Ammatillisen tutkinnon osan lukio-opinnot ja muut opintovalmiuksia tukevat opinnot säilyvät" in {
    val osasuoritukset = opiskeluoikeudet
      .collect { case ("ammatillinen - reformin mukainen perustutkinto", oo) => lue(oo) }
      .flatMap(_.toSeq)
      .flatMap(_.suoritukset)
      .collect { case s: SdgAmmatillisenTutkinnonSuoritus => s }
      .flatMap(_.osasuoritukset.toList.flatten)
      .collect { case s: SdgAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus => s }
      .flatMap(_.osasuoritukset.toList.flatten)

    osasuoritukset.collect { case s: SdgLukioOpintojenSuoritus => s } should not be empty
    osasuoritukset.collect { case s: SdgMuidenOpintovalmiuksiaTukevienOpintojenSuoritus => s } should not be empty
  }
}
