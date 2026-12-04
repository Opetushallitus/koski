package fi.oph.koski.servlet

import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.log.{LogUtils, Logging}
import jakarta.servlet.http.{HttpServletRequest, HttpServletResponse}
import jakarta.servlet.{Filter, FilterChain, ServletRequest, ServletResponse}

import java.net.URI
import scala.util.Try

// CSRF-suojaus: torjuu toiselta sivustolta tulevat tilaa muuttavat selainpyynnöt. Selain kertoo pyynnön lähteen
// Sec-Fetch-Site-otsakkeessa (vanhemmat selaimet vain Origin-otsakkeessa), eikä sivun skripti voi muuttaa niitä.
// Pyyntö, jossa kumpaakaan otsaketta ei ole, ei tule selaimesta (tiedonsiirrot, luovutuspalvelu, CAS:n
// uloskirjautumiskutsu), eikä CSRF koske sitä.
class CrossSiteRequestFilter extends Filter with Logging {
  override def doFilter(req: ServletRequest, res: ServletResponse, chain: FilterChain): Unit = {
    val request = req.asInstanceOf[HttpServletRequest]
    CrossSiteRequestFilter.hylkäyksenSyy(
      metodi = request.getMethod,
      servletinPolku = request.getServletPath,
      secFetchSite = Option(request.getHeader("Sec-Fetch-Site")),
      secFetchMode = Option(request.getHeader("Sec-Fetch-Mode")),
      origin = Option(request.getHeader("Origin")),
      pyynnönOsoite = CrossSiteRequestFilter.pyynnönOsoite(request.getServerName, request.getServerPort)
    ) match {
      case None =>
        chain.doFilter(req, res)
      case Some(syy) =>
        logger.warn(s"CSRF-suojaus esti pyynnön ${request.getMethod} ${LogUtils.maskSensitiveInformation(request.getRequestURI)}: $syy")
        val status = KoskiErrorCategory.forbidden.toiseltaSivustolta()
        val response = res.asInstanceOf[HttpServletResponse]
        response.setStatus(status.statusCode)
        response.setContentType("application/json;charset=utf-8")
        response.getWriter.print(JsonSerializer.writeWithRoot(status.errors))
    }
  }
}

object CrossSiteRequestFilter {
  private val turvallisetMetodit = Set("GET", "HEAD", "OPTIONS", "TRACE")

  // Selain lähettää CSP-raportit ilman kirjautumista, ja palvelu vain kirjaa ne. Tarkistus voisi pudottaa raportteja,
  // koska raporttipyyntöjen Sec-Fetch-Site-arvo vaihtelee selaimittain.
  private val vapautetutServletit = Set("/koski/api/frontendvalvonta")

  def hylkäyksenSyy(
    metodi: String,
    servletinPolku: String,
    secFetchSite: Option[String],
    secFetchMode: Option[String],
    origin: Option[String],
    pyynnönOsoite: String
  ): Option[String] =
    if (turvallisetMetodit.contains(metodi.toUpperCase) || vapautetutServletit.contains(servletinPolku)) {
      None
    } else {
      (secFetchSite, origin) match {
        case (Some("same-origin" | "none"), _) =>
          None
        case (Some(site), _) =>
          Some(s"${lähdeSecFetchSitenMukaan(site)} " +
            s"(Sec-Fetch-Site: $site, Sec-Fetch-Mode: ${secFetchMode.getOrElse("-")}, Origin: ${origin.getOrElse("-")})")
        case (None, Some(o)) if originOsoite(o).exists(_.equalsIgnoreCase(pyynnönOsoite)) =>
          None
        case (None, Some(o)) =>
          Some(s"Origin $o ei vastaa pyynnön osoitetta $pyynnönOsoite")
        case (None, None) =>
          None
      }
    }

  private def lähdeSecFetchSitenMukaan(site: String): String = site match {
    case "cross-site" => "selaimen mukaan pyyntö tuli toiselta sivustolta"
    case "same-site" => "selaimen mukaan pyyntö tuli saman sivuston toisesta palvelusta eli eri alidomainista"
    case _ => "selaimen mukaan pyyntö ei tullut Kosken omalta sivulta"
  }

  // Sama osoite, josta Koski muodostaa uudelleenohjauksensa. Selaimet jättävät oletusportin pois Origin-otsakkeesta.
  def pyynnönOsoite(palvelin: String, portti: Int): String = portti match {
    case 80 | 443 => palvelin
    case _ => s"$palvelin:$portti"
  }

  private def originOsoite(origin: String): Option[String] =
    Try(URI.create(origin)).toOption
      .filter(uri => uri.getScheme != null && uri.getHost != null)
      .map(uri => if (uri.getPort == -1) uri.getHost else s"${uri.getHost}:${uri.getPort}")
}
