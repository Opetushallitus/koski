package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.henkilo.Hetu
import fi.oph.koski.http.{HttpStatus, JsonErrorMessage, KoskiErrorCategory}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.luovutuspalvelu.{HetuRequest, Luovutuspalvelukumppani, LuovutuspalveluHeaderAuthenticationSupport, RequiresLuovutuspalvelu}
import fi.oph.koski.opiskeluoikeus.OpiskeluoikeusOid
import fi.oph.koski.schema.Henkilö
import fi.oph.koski.servlet.{KoskiSpecificApiServlet, NoCache, ObservableSupport}
import org.json4s.JsonAST.JValue

class KelaServlet(implicit val application: KoskiApplication) extends KoskiSpecificApiServlet with RequiresLuovutuspalvelu with LuovutuspalveluHeaderAuthenticationSupport with NoCache with ObservableSupport {
  val kumppani: Luovutuspalvelukumppani = Luovutuspalvelukumppani.Kela

  post("/hetu") {
    withJsonBody { json =>
      val hetu = HetuRequest.parse(json)
        .flatMap(hetu => application.hetu.validate(hetu))
      val oppija = hetu.flatMap(application.kelaService.findKelaOppijaByHetu(_)(session))
      renderEither(oppija)
    }()
  }

  post("/hetut") {
    withJsonBody { json =>
      KelaRequest.parseBulk(json) match {
        case Right(hetut) => {
          val validitHetut = hetut.filter(hetu => application.hetu.validate(hetu).isRight)
          if (hetut.length != validitHetut.length) {
            logger.warn(s"Kelan pyynnöstä filtteröitiin pois ${hetut.length - validitHetut.length}/${hetut.length} epävalidia hetua")
          }
          streamResponse[JValue](application.kelaService.streamOppijatByHetu(validitHetut)(session), session)
        }
        case Left(status) =>
          haltWithStatus(status)
      }
    }()
  }

  get("/versiohistoria/:opiskeluoikeusOid") {
    renderOption[List[KelaOpiskeluoikeusHistoryPatch]](KoskiErrorCategory.notFound.opiskeluoikeuttaEiLöydyTaiEiOikeuksia) {
      application.kelaService.opiskeluoikeudenHistoria(getStringParam("opiskeluoikeusOid"))(session)
    }
  }

  get("/versiohistoria/:opiskeluoikeusOid/:version") {
    val oppija = for {
      opiskeluoikeusOid <- OpiskeluoikeusOid.validateOpiskeluoikeusOid(getStringParam("opiskeluoikeusOid"))
      oppija <- application.kelaService.findKelaOppijaVersion(opiskeluoikeusOid, getIntegerParam("version"))(session)
    } yield oppija

    renderEither(oppija)
  }
}

object KelaRequest {
  def parseBulk(json : JValue): Either[HttpStatus, Seq[Henkilö.Hetu]] = {
    val MaxHetus = 1000

    JsonSerializer.validateAndExtract[KelaBulkRequest](json)
      .left.map(errors => KoskiErrorCategory.badRequest.validation.jsonSchema(JsonErrorMessage(errors)))
      .filterOrElse(_.hetut.length <= MaxHetus, KoskiErrorCategory.badRequest(s"Liian monta hetua, enintään $MaxHetus sallittu"))
      .flatMap(req => HttpStatus.foldEithers(req.hetut.map(Hetu.validFormat)))
  }
}

case class KelaBulkRequest(hetut: List[String])
