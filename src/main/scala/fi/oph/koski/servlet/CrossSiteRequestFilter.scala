package fi.oph.koski.servlet

import com.typesafe.config.Config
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
class CrossSiteRequestFilter(sallitutOriginit: Set[String]) extends Filter with Logging {
  override def doFilter(req: ServletRequest, res: ServletResponse, chain: FilterChain): Unit = {
    val request = req.asInstanceOf[HttpServletRequest]
    CrossSiteRequestFilter.hylkäyksenSyy(
      metodi = request.getMethod,
      servletinPolku = request.getServletPath,
      secFetchSite = Option(request.getHeader("Sec-Fetch-Site")),
      secFetchMode = Option(request.getHeader("Sec-Fetch-Mode")),
      origin = Option(request.getHeader("Origin")),
      sallitutOriginit = sallitutOriginit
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
    sallitutOriginit: Set[String]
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
        case (None, Some(o)) if sallitutOriginit.contains(o.toLowerCase) =>
          None
        case (None, Some(o)) =>
          Some(s"Origin $o ei ole Kosken osoite (sallitut: ${sallitutOriginit.toList.sorted.mkString(", ")})")
        case (None, None) =>
          None
      }
    }

  private def lähdeSecFetchSitenMukaan(site: String): String = site match {
    case "cross-site" => "selaimen mukaan pyyntö tuli toiselta sivustolta"
    case "same-site" => "selaimen mukaan pyyntö tuli saman sivuston toisesta palvelusta eli eri alidomainista"
    case _ => "selaimen mukaan pyyntö ei tullut Kosken omalta sivulta"
  }

  def sallitutOriginit(config: Config): Set[String] = {
    val urlit = List("koski.root.url", "opintopolku.virkailija.url", "opintopolku.oppija.url").map(config.getString)
    val oppijanKieliversioidenUrlit = List("koski.oppija.domain.sv", "koski.oppija.domain.en")
      .map(config.getString)
      .filter(_.nonEmpty)
      .map(domain => s"https://$domain")
    (urlit ++ oppijanKieliversioidenUrlit).flatMap(origin).toSet
  }

  private def origin(url: String): Option[String] =
    Try(URI.create(url)).toOption
      .filter(uri => uri.getScheme != null && uri.getHost != null)
      .map { uri =>
        val portti = if (uri.getPort == -1) "" else s":${uri.getPort}"
        s"${uri.getScheme}://${uri.getHost}$portti".toLowerCase
      }
}
