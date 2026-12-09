package fi.oph.koski.json

import fi.oph.koski.db.KoskiOpiskeluoikeusRow
import fi.oph.koski.koskiuser.Rooli.Role
import fi.oph.koski.schema.annotation.{RedundantData, SensitiveData}
import fi.oph.koski.schema.{FilterNonAnnotationableSensitiveData, Henkilö, KoskeenTallennettavaOpiskeluoikeus, KoskiSchema, Opiskeluoikeus, Oppija}
import fi.oph.scalaschema.{ClassSchema, Metadata, Property, SerializationContext}
import org.json4s.JValue

import scala.collection.immutable

case class SensitiveAndRedundantDataFilter(user: SensitiveDataAllowed) {
  private implicit val implicitUser: SensitiveDataAllowed = user

  def filterSensitiveData(s: ClassSchema, p: Property) = if (shouldHideField(p.metadata)) Nil else List(p)

  def serializationContext = SerializationContext(KoskiSchema.schemaFactory, filterSensitiveData, objectProcessor = filterByOpiskeluoikeus)

  private def filterByOpiskeluoikeus(x: Any, context: SerializationContext): (Any, SerializationContext) = x match {
    case oo: Opiskeluoikeus =>
      val opiskeluoikeusUser = user.forOpiskeluoikeus(oo)
      if (opiskeluoikeusUser eq user) {
        (x, context)
      } else {
        val opiskeluoikeusFilter = SensitiveAndRedundantDataFilter(opiskeluoikeusUser)
        val filtered = oo match {
          case k: KoskeenTallennettavaOpiskeluoikeus => FilterNonAnnotationableSensitiveData.filter(k)(opiskeluoikeusUser)
          case _ => oo
        }
        (filtered, context.copy(propertyProcessor = (s, p) => if (opiskeluoikeusFilter.shouldHideField(p.metadata)) Nil else context.propertyProcessor(s, p)))
      }
    case _ => (x, context)
  }

  def rowSerializer: ((Henkilö, immutable.Seq[KoskiOpiskeluoikeusRow])) => JValue = {
    def ser(tuple: (Henkilö, immutable.Seq[KoskiOpiskeluoikeusRow])) = {
      JsonSerializer.serialize(Oppija(tuple._1, tuple._2.map(_.toOpiskeluoikeusUnsafe(user))))
    }
    ser
  }

  def shouldHideField(metadata: List[Metadata]): Boolean =
    metadata.exists {
    case SensitiveData(allowedRoles) => !user.sensitiveDataAllowed(allowedRoles)
    case RedundantData() => true
    case _ => false
  }
}

trait SensitiveDataAllowed {
  def sensitiveDataAllowed(allowedRoles: Set[Role]): Boolean
  def forOpiskeluoikeus(opiskeluoikeus: Opiskeluoikeus): SensitiveDataAllowed = this
}

object SensitiveDataAllowed {
  lazy val SystemUser = new SensitiveDataAllowed { def sensitiveDataAllowed(requiredRoles: Set[Role]) = true }
}
