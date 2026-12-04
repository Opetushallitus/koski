package fi.oph.koski.migri

import fi.oph.koski.config.{Environment, KoskiApplication, SecretsManager}
import fi.oph.koski.henkilo.{HenkilöOid, Hetu}
import fi.oph.koski.http.{HttpStatus, JsonErrorMessage, KoskiErrorCategory}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.luovutuspalvelu.{Luovutuspalvelukumppani, LuovutuspalveluHeaderAuthenticationSupport, RequiresLuovutuspalvelu}
import fi.oph.koski.servlet.{KoskiSpecificApiServlet, NoCache, RawJsonResponse}
import org.json4s.JValue

class MigriServlet(implicit val application: KoskiApplication) extends KoskiSpecificApiServlet with RequiresLuovutuspalvelu with LuovutuspalveluHeaderAuthenticationSupport with NoCache {
  val kumppani: Luovutuspalvelukumppani = Luovutuspalvelukumppani.Migri

  lazy val migriService =
    if (Environment.isMockEnvironment(application.config)) new MockMigriService else new RemoteMigriService

  private lazy val migriOppijaService = new MigriOppijaService(application)

  private lazy val secretsManager = new SecretsManager

  post("/hetu") {
    val ykitiedot = ykitiedotPyydetty
    withJsonBody { json =>
      renderEither(extractAndValidateHetu(json).flatMap(migriOppijaService.findByHetu(_, ykitiedot)(session)))
    }()
  }

  post("/oid") {
    val ykitiedot = ykitiedotPyydetty
    withJsonBody { json =>
      renderEither(extractAndValidateOid(json).flatMap(migriOppijaService.findByOid(_, ykitiedot)(session)))
    }()
  }

  private def ykitiedotPyydetty: Boolean = params.getAs[Boolean]("ykitiedot").getOrElse(false)

  post("/valinta/oid") {
    withJsonBody { json =>
      renderEither(extractAndValidateOids(json).flatMap(valintaTiedotOideilla))
    }()
  }

  post("/valinta/hetut") {
    withJsonBody { json =>
      renderEither(extractAndValidateHetus(json).flatMap(valintaTiedotHetuilla))
    }()
  }

  private def extractAndValidateHetu(json: JValue): Either[HttpStatus, String] =
    JsonSerializer.validateAndExtract[MigriHetuRequest](json)
      .left.map(errors => KoskiErrorCategory.badRequest.validation.jsonSchema(JsonErrorMessage(errors)))
      .flatMap(req => Hetu.validFormat(req.hetu))

  private def extractAndValidateOid(json: JValue): Either[HttpStatus, String] =
    JsonSerializer.validateAndExtract[MigriOidRequest](json)
      .left.map(errors => KoskiErrorCategory.badRequest.validation.jsonSchema(JsonErrorMessage(errors)))
      .flatMap(req => HenkilöOid.validateHenkilöOid(req.oid))

  private def extractAndValidateOids(json: JValue): Either[HttpStatus, List[String]] =
    JsonSerializer.validateAndExtract[MigriOidsRequest](json)
      .left.map(errors => KoskiErrorCategory.badRequest.validation.jsonSchema(JsonErrorMessage(errors)))
      .map(req => req.oids)

  private def extractAndValidateHetus(json: JValue): Either[HttpStatus, List[String]] =
    JsonSerializer.validateAndExtract[MigriHetusRequest](json)
      .left.map(errors => KoskiErrorCategory.badRequest.validation.jsonSchema(JsonErrorMessage(errors)))
      .map(req => req.hetut)

  private def valintaTiedotOideilla(oids: List[String]): Either[HttpStatus, RawJsonResponse] = {
    migriService.getByOids(oids, migriCredentials())
  }

  private def valintaTiedotHetuilla(hetut: List[String]): Either[HttpStatus, RawJsonResponse] = {
    migriService.getByHetus(hetut, migriCredentials())
  }

  private def migriCredentials(): MigriCredentials = {
    if (Environment.usesAwsSecretsManager) {
      val password = secretsManager.getPlainSecret("luovutuspalvelu-v2-migripk")
      MigriCredentials("migripk", password)
    } else {
      // In mock environment, use the username from the certificate-authenticated session
      MigriCredentials(session.user.username, session.user.username)
    }
  }
}

case class MigriHetuRequest(hetu: String)

case class MigriOidRequest(oid: String)

case class MigriOidsRequest(oids: List[String])

case class MigriHetusRequest(hetut: List[String])
