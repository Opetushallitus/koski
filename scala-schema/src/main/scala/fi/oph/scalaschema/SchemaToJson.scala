package fi.oph.scalaschema

import java.time.{LocalDate, LocalDateTime}

import fi.oph.scalaschema.annotation.{DefaultValue, SkipSerialization}
import org.json4s.ext.JodaTimeSerializers
import org.json4s.{DefaultFormats, Extraction, Formats}
import org.json4s.JsonAST._

trait SchemaJsonDecorator {
  def decorateClass(schema: ClassSchema, json: JObject): JObject = json
  def decorateProperty(property: Property, json: JObject): JObject = json
}
object SchemaJsonDecorator {
  object Noop extends SchemaJsonDecorator
}

object SchemaFilters {
  def stripSkipSerialization(schema: Schema): Schema =
    schema.mapItems {
      case cs: ClassSchema =>
        val filteredDefs = cs.definitions.map(d => stripSkipSerialization(d).asInstanceOf[SchemaWithClassName])
        cs.copy(
          properties = cs.properties.filterNot(_.metadata.exists(_.isInstanceOf[SkipSerialization])),
          definitions = filteredDefs
        )
      case other => other
    }
}

object SchemaToJson {
  private implicit val jsonFormats: Formats = new DefaultFormats {
    override def dateFormatter = {
      val format = super.dateFormatter
      format.setTimeZone(DefaultFormats.UTC)
      format
    }
  } ++ JodaTimeSerializers.all

  def toJsonSchema(t: Schema)(implicit decorator: SchemaJsonDecorator = SchemaJsonDecorator.Noop): JObject = {
    val cleaned = SchemaFilters.stripSkipSerialization(t)
    val json = appendMetadata(toJsonSchemaWithoutMetadata(cleaned), t.metadata)
    cleaned match {
      case c: ClassSchema => decorator.decorateClass(c, json)
      case _ => json
    }
  }

  private def toJsonSchemaWithoutMetadata(t: Schema)(implicit decorator: SchemaJsonDecorator): JObject = t match {
    case DateSchema(dateType) => JObject(List("type" -> JString("string"), "format" -> JString(dateFormat(dateType))))
    case StringSchema(enumValues) => withMinLength(simpleObjectToJson("string", enumValues), Some(1))
    case BooleanSchema(enumValues) => simpleObjectToJson("boolean", enumValues)
    case NumberSchema(_, enumValues) => simpleObjectToJson("number", enumValues)
    case ListSchema(x) => JObject("type" -> JString("array"), ("items" -> toJsonSchema(x)))
    case MapSchema(x) => JObject("type" -> JString("object"), ("patternProperties" -> JObject(".*" -> toJsonSchema(x))))
    case OptionalSchema(x) => toJsonSchemaWithoutMetadata(x)
    case t: ClassRefSchema => JObject(
      ("$ref" -> JString("#/definitions/" + t.definitionName))
    )
    case s: ClassSchema if s.readFlattened.isDefined => toJsonSchemaWithoutMetadata(s.asAnyOfSchema)
    case t: ClassSchema => JObject(List(
      ("type" -> JString("object")),
      ("properties" -> toJsonProperties(t.properties)))
      ++ (if (!t.specialized) { List(("id" -> JString("#" + t.definitionName))) } else Nil )
      ++ List(
      ("additionalProperties" -> JBool(false)),
      ("title" -> JString(t.title))
    ) ++ toRequiredProperties(t.properties).toList
      ++ toDefinitionProperty(t.definitions).toList
    )
    case AnyOfSchema(_, alternatives, _, definitions) => JObject(
      List("anyOf" -> JArray(alternatives.map(toJsonSchemaWithoutMetadata(_)))) ++ toDefinitionProperty(definitions).toList
    )
    case FlattenedSchema(classSchema, property) => toJsonSchemaWithoutMetadata(property.schema)
    case AnySchema() => JObject()
    case AnyObjectSchema() => JObject("type" -> JString("object"))
    case AnyListSchema() => JObject("type" -> JString("array"))
  }

  private def dateFormat(dateType: Class[_]): String =
    if (dateType == classOf[LocalDate]) {
      "date"
    } else if (dateType == classOf[LocalDateTime]) {
      // Not a JSON Schema built-in: https://spec.openapis.org/registry/format/date-time-local.html
      // The built-in date-time requires a UTC offset.
      "date-time-local"
    } else {
      "date-time"
    }

  private def simpleObjectToJson(tyep: String, enumValues: Option[List[Any]]): JObject = {
    addOptionalField(JObject(List("type" -> JString(tyep))), toEnumValueProperty(enumValues))
  }

  private def withMinLength(obj: JObject, minLength: Option[Int]) = {
    addOptionalField(obj, minLength.map { len => ("minLength" -> JInt(len)) })
  }

  private def addOptionalField(obj: JObject, field: Option[(String, JValue)]) = field match {
    case Some((name, value)) => obj.merge(JObject(List((name, value))))
    case _ => obj
  }

  private def toEnumValueProperty(enumValues: Option[List[Any]]): Option[(String, JValue)] = {
    enumValues.map(enumValues => ("enum", Extraction.decompose(enumValues)))
  }

  private def toJsonProperties(properties: List[Property])(implicit decorator: SchemaJsonDecorator): JValue = {
    JObject(properties.map { property =>
        val json = appendMetadata(appendMetadata(toJsonSchemaWithoutMetadata(property.schema), property.metadata), property.schema.metadata)
        val withSynthetic = if (property.synthetic || property.computed) json.merge(JObject("synthetic" -> JBool(true))) else json
        (property.key, decorator.decorateProperty(property, withSynthetic))
    })
  }

  private def toRequiredProperties(properties: List[Property]): Option[(String, JValue)] = {
    val requiredProperties = properties.toList.filter(property => !property.schema.isInstanceOf[OptionalSchema] && !property.metadata.find{_.isInstanceOf[DefaultValue]}.isDefined)
    requiredProperties match {
      case Nil => None
      case _ => Some(("required", JArray(requiredProperties.map{property => JString(property.key)})))
    }
  }

  private def toDefinitionProperty(definitions: List[SchemaWithClassName])(implicit decorator: SchemaJsonDecorator): Option[(String, JValue)] = definitions.flatMap {
    case x: ClassSchema => List(x)
    case _ => Nil
  } match {
    case Nil => None
    case _ =>
      failOnDuplicateDefinitionName(definitions)
      Some(("definitions", JObject(definitions.map(definition => (definition.definitionName, toJsonSchema(definition))))))
  }

  private def failOnDuplicateDefinitionName(definitions: List[SchemaWithClassName]): Unit = {
    val seenDefinitionNames = scala.collection.mutable.Set.empty[String]

    definitions.foreach { definition =>
      val definitionName = definition.definitionName
      if (!seenDefinitionNames.add(definitionName)) {
        throw new RuntimeException(s"Duplicate JSON schema definition name: $definitionName")
      }
    }
  }

  private def appendMetadata(obj: JObject, metadata: List[Metadata]): JObject = {
    metadata.foldLeft(obj) { case (obj: JObject, metadata: Metadata) =>
      metadata.appendMetadataToJsonSchema(obj)
    }
  }
}
