package fi.oph.koski.config

object RunMode extends Enumeration {
  type RunMode = Value
  val NORMAL, GENERATE_RAPORTOINTIKANTA, YTR_DOWNLOAD, KORJAA_PERUSTEIDEN_NIMET = Value

  def get: RunMode = (sys.env.get("KORJAA_PERUSTEIDEN_NIMET"), sys.env.get("GENERATE_RAPORTOINTIKANTA"), sys.env.get("YTR_DOWNLOAD")) match {
    case (Some("dryrun" | "save"), _, _) => KORJAA_PERUSTEIDEN_NIMET
    case (Some(s), _, _) => throw new RuntimeException(s"Odottamaton arvo muuttujalla KORJAA_PERUSTEIDEN_NIMET: ${s} (sallitut arvot: dryrun, save)")
    case (_, Some("full"), _) => GENERATE_RAPORTOINTIKANTA
    case (_, Some("update"), _) => GENERATE_RAPORTOINTIKANTA
    case (_, Some(s), _) => throw new RuntimeException(s"Odottaman arvo muuttujalla GENERATE_RAPORTOINTIKANTA: ${s} (sallitut arvot: full, update)")
    case (_, _, Some("true")) => YTR_DOWNLOAD
    case (_, _, Some(s)) => throw new RuntimeException(s"Odottaman arvo muuttujalla DOWNLOAD_YTR: ${s} (sallitut arvot: true)")
    case (None, None, None) => NORMAL
  }

  def isFullReload: Boolean = sys.env.get("GENERATE_RAPORTOINTIKANTA").contains("full")

  def tallennaKorjatutPerusteidenNimet: Boolean = sys.env.get("KORJAA_PERUSTEIDEN_NIMET").contains("save")
}
