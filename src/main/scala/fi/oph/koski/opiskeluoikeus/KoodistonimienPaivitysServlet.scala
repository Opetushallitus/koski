package fi.oph.koski.opiskeluoikeus

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.koskiuser.RequiresVirkailijaOrPalvelukäyttäjä
import fi.oph.koski.koskiuser.Rooli.OPHPAAKAYTTAJA
import fi.oph.koski.servlet.{KoskiSpecificApiServlet, NoCache}

class KoodistonimienPaivitysServlet(implicit val application: KoskiApplication)
  extends KoskiSpecificApiServlet
    with RequiresVirkailijaOrPalvelukäyttäjä
    with NoCache
{
  private val service = new KoodistonimienPaivitysService(application)

  // Päivitys käsittelee kaikkien organisaatioiden opiskeluoikeuksia.
  before() {
    if (!session.hasRole(OPHPAAKAYTTAJA)) {
      haltWithStatus(KoskiErrorCategory.forbidden("Sallittu vain OPH-pääkäyttäjälle"))
    }
  }

  post("/") {
    withJsonBody { json =>
      renderEither(service.päivitä(extractOrHalt[KoodistonimienPäivitysPyyntö](json))(session))
    }()
  }
}
