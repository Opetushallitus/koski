package fi.oph.koski.luovutuspalvelu

import fi.oph.koski.henkilo.Hetu
import fi.oph.koski.http.{HttpStatus, JsonErrorMessage, KoskiErrorCategory}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.schema.Henkilö
import org.json4s.JValue

case class HetuRequest(hetu: String)

object HetuRequest {
  // Tarkistaa vain muodon. Täysi tarkistus (application.hetu.validate) muuttaisi Migrin ja SDG:n vastausta
  // virheelliseen hetuun, joten sitä käytetään vain Kelan ja Suomi.fi:n rajapinnoissa, joissa se on jo ollut.
  def parse(json: JValue): Either[HttpStatus, Henkilö.Hetu] =
    JsonSerializer.validateAndExtract[HetuRequest](json)
      .left.map(errors => KoskiErrorCategory.badRequest.validation.jsonSchema(JsonErrorMessage(errors)))
      .flatMap(req => Hetu.validFormat(req.hetu))
}
