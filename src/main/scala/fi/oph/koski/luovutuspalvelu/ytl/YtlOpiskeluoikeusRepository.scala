package fi.oph.koski.luovutuspalvelu.ytl

import fi.oph.koski.history.RawOpiskeluoikeusData
import fi.oph.koski.opiskeluoikeus.OppijanOpiskeluoikeudetRepository
import fi.oph.koski.schema.KoskiSchema
import fi.oph.koski.validation.ValidatingAndResolvingExtractor
import org.json4s.MappingException

import java.time.Instant

class YtlOpiskeluoikeusRepository(
  repository: OppijanOpiskeluoikeudetRepository,
  validatingAndResolvingExtractor: ValidatingAndResolvingExtractor
) {
  def getOppijanKaikkiOpiskeluoikeudetJosJokinNiistäOnPäivittynytAikaleimanJälkeen(
    palautettavatOpiskeluoikeudenTyypit: Seq[String],
    oppijaMasterOids: Seq[String],
    aikaleimaInstant: Option[Instant]
  ): Seq[OppijanOpiskeluoikeusRow] =
    repository.hae(
      oppijaMasterOids = oppijaMasterOids,
      koulutusmuodot = Some(palautettavatOpiskeluoikeudenTyypit),
      sisällytäMitätöidyt = true,
      muuttuneetJälkeen = aikaleimaInstant
    ).map(row => OppijanOpiskeluoikeusRow(
      masterOppijaOid = row.masterOppijaOid,
      mitätöity = row.mitätöity,
      mitätöityAikaleimanJälkeen = row.mitätöityAikaleimanJälkeen,
      opiskeluoikeus = deserialize(row.raw)
    ))

  private def deserialize(raw: RawOpiskeluoikeusData): YtlOpiskeluoikeus =
    validatingAndResolvingExtractor.extract[YtlOpiskeluoikeus](
      KoskiSchema.lenientDeserializationWithIgnoringNonValidatingListItems
    )(raw.readAsJValue) match {
      case Right(oo) => oo
      case Left(errors) => throw new MappingException(s"Error deserializing YTL opiskeluoikeus ${raw.oid}: ${errors}")
    }
}

case class OppijanOpiskeluoikeusRow(
  masterOppijaOid: String,
  mitätöity: Boolean,
  mitätöityAikaleimanJälkeen: Boolean,
  opiskeluoikeus: YtlOpiskeluoikeus
)
