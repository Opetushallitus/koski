package fi.oph.koski.opiskeluoikeus


import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.db.KoskiOpiskeluoikeusRow
import fi.oph.koski.executors.GlobalExecutionContext
import fi.oph.koski.henkilo.{HenkilöRepository, HenkilönTunnisteet, Hetu, LaajatOppijaHenkilöTiedot, PossiblyUnverifiedHenkilöOid, UnverifiedHenkilöOid}
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log.Logging
import fi.oph.koski.schema.Henkilö.Oid
import fi.oph.koski.schema.{KoskeenTallennettavaOpiskeluoikeus, LähdejärjestelmäId, LähdejärjestelmäkytkennänPurkaminen, LähdejärjestelmäkytkentäPurettavissa, Opiskeluoikeus}
import fi.oph.koski.turvakielto.TurvakieltoService
import fi.oph.koski.virta.VirtaError
import fi.oph.koski.util.{Futures, Timer, WithWarnings}
import fi.oph.koski.validation.LahdejarjestelmakytkennanPurkaminenValidation

import scala.concurrent.Future
import scala.util.{Failure, Success, Try}

class CompositeOpiskeluoikeusRepository(main: KoskiOpiskeluoikeusRepository, virta: AuxiliaryOpiskeluoikeusRepository, ytr: AuxiliaryOpiskeluoikeusRepository, hetuValidator: Hetu) extends GlobalExecutionContext with Logging {

  private def withErrorLogging[T](fun: () => T)(implicit user: KoskiSpecificSession): T = {
    Try(fun()) match {
      case Success(s) => s
      case Failure(t) if t.isInstanceOf[java.lang.reflect.UndeclaredThrowableException] && Option(t.getCause).nonEmpty =>
        logger.error(t.getCause)(s"${t.getCause}: ${t.getMessage}")
        throw t
      case Failure(t) =>
        throw t
    }
  }

  def filterOppijat[A <: HenkilönTunnisteet](oppijat: List[A])(implicit user: KoskiSpecificSession): List[A] = {
    val found1 = main.filterOppijat(oppijat)
    val left1 = oppijat.diff(found1)
    val found2 = virta.filterOppijat(left1)
    val left2 = left1.diff(found2)
    val found3 = ytr.filterOppijat(left2)
    found1 ++ found2 ++ found3
  }

  def findByOid(oid: String)(implicit user: KoskiSpecificSession): Either[HttpStatus, KoskiOpiskeluoikeusRow] =
    main.findByOid(oid)

  def createOrUpdate(
    oppijaOid: PossiblyUnverifiedHenkilöOid,
    opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus,
    allowUpdate: Boolean,
    allowDeleteCompleted: Boolean = false,
    skipValidations: Boolean = false,
    oppijanKaikkiOidit: List[Oid] = Nil
  )(
    implicit user: KoskiSpecificSession
  ): Either[HttpStatus, CreateOrUpdateResult] =
    withErrorLogging(() => main.createOrUpdate(oppijaOid, opiskeluoikeus, allowUpdate, allowDeleteCompleted, skipValidations, oppijanKaikkiOidit))

  // Logs how long the task waited for a free thread in the global pool; the repositories' own timings start only after that.
  private def futureWithQueueTiming[T](blockname: String)(body: => T): Future[T] = {
    val queueTimer = new Timer(s"$blockname queue", thresholdMs = 50, getClass)
    Future {
      queueTimer.complete(())
      body
    }
  }

  def mapFailureToVirtaUnavailable(result: Try[Seq[Opiskeluoikeus]], oid: String): Try[WithWarnings[Seq[Opiskeluoikeus]]] = {
    result match {
      case Failure(exception) if VirtaError.isExpectedFailure(exception) =>
        logger.warn(s"Failed to fetch Virta data for $oid: ${exception.getMessage}")
      case Failure(exception) =>
        logger.error(exception)(s"Failed to fetch Virta data for $oid")
      case Success(_) =>
    }
    Success(WithWarnings.fromTry(result, KoskiErrorCategory.unavailable.virta(), Nil))
  }

  def mapFailureToYtrUnavailable(result: Try[Seq[Opiskeluoikeus]], oid: String): Try[WithWarnings[Seq[Opiskeluoikeus]]] = {
    result match {
      case Failure(exception) => logger.error(exception)(s"Failed to fetch YTR data for $oid")
      case Success(_) =>
    }
    Success(WithWarnings.fromTry(result, KoskiErrorCategory.unavailable.ytr(), Nil))
  }

  def findByOppija(tunnisteet: HenkilönTunnisteet, useVirta: Boolean, useYtr: Boolean)(implicit user: KoskiSpecificSession): WithWarnings[Seq[Opiskeluoikeus]] = {
    val oid = tunnisteet.oid

    val mainResult = withErrorLogging(() => main.findByOppijaOids(tunnisteet.oid :: tunnisteet.linkitetytOidit))
    val ytrResultFuture = futureWithQueueTiming("ytr findByOppija") { if (useYtr) ytr.findByOppija(tunnisteet) else Nil }.transform(mapFailureToYtrUnavailable(_, oid))
    val ytrResult = Futures.await(ytrResultFuture)

    val virtaResultFuture = {
      // Vaikka Kosken testiympäristöissä synteettiset hetut sallitaan, Virrassa ne eivät toimi, joten käytetään Virran kanssa oideja
      val hetu = tunnisteet.hetu.getOrElse("")
      val isRealHetu = hetuValidator.validate(hetu) match {
        case Right(_) => true
        case _ => false
      }

      futureWithQueueTiming("virta findByOppija") { if (useVirta) virta.findByOppija(if (isRealHetu) { tunnisteet } else { tunnisteet.ilmanHetua }) else Nil }.transform(mapFailureToVirtaUnavailable(_, oid))
    }
    val virtaResult = Futures.await(virtaResultFuture)
    WithWarnings(mainResult ++ virtaResult.getIgnoringWarnings ++ ytrResult.getIgnoringWarnings, virtaResult.warnings ++ ytrResult.warnings)
  }

  def findByCurrentUser(tunnisteet: HenkilönTunnisteet)(implicit user: KoskiSpecificSession): WithWarnings[Seq[Opiskeluoikeus]] = {
    val oid = tunnisteet.oid
    val virtaResultFuture = futureWithQueueTiming("virta findByCurrentUser") { virta.findByCurrentUser(tunnisteet) }.transform(mapFailureToVirtaUnavailable(_, oid))
    val ytrResultFuture = futureWithQueueTiming("ytr findByCurrentUser") { ytr.findByCurrentUser(tunnisteet) }.transform(mapFailureToYtrUnavailable(_, oid))
    val mainResult = main.findByCurrentUserOids(tunnisteet.oid :: tunnisteet.linkitetytOidit)
    val virtaResult = Futures.await(virtaResultFuture)
    val ytrResult = Futures.await(ytrResultFuture)
    WithWarnings(mainResult ++ virtaResult.getIgnoringWarnings ++ ytrResult.getIgnoringWarnings, virtaResult.warnings ++ ytrResult.warnings)
  }

  def findHuollettavaByOppija(tunnisteet: HenkilönTunnisteet)(implicit user: KoskiSpecificSession): WithWarnings[Seq[Opiskeluoikeus]] = {
    val oid = tunnisteet.oid
    val virtaResultFuture = futureWithQueueTiming("virta findHuollettavaByOppija") { virta.findHuollettavaByOppija(tunnisteet) }.transform(mapFailureToVirtaUnavailable(_, oid))
    val ytrResultFuture = futureWithQueueTiming("ytr findHuollettavaByOppija") { ytr.findHuollettavaByOppija(tunnisteet) }.transform(mapFailureToYtrUnavailable(_, oid))
    val mainResult = main.findHuollettavaByOppijaOids(tunnisteet.oid :: tunnisteet.linkitetytOidit)
    val virtaResult = Futures.await(virtaResultFuture)
    val ytrResult = Futures.await(ytrResultFuture)

    val opiskeluoikeudet = mainResult ++ virtaResult.getIgnoringWarnings ++ ytrResult.getIgnoringWarnings
    val siivotutOpiskeluoikeudet = tunnisteet match {
      case h: LaajatOppijaHenkilöTiedot if h.turvakielto => opiskeluoikeudet.map(TurvakieltoService.poistaOpiskeluoikeudenTurvakiellonAlaisetTiedot)
      case _ => opiskeluoikeudet
    }

    WithWarnings(siivotutOpiskeluoikeudet, virtaResult.warnings ++ ytrResult.warnings)
  }

  def getPerusopetuksenAikavälitIlmanKäyttöoikeustarkistusta(tallennettavaOpiskeluoikeus: Option[KoskeenTallennettavaOpiskeluoikeus], oppijaOid: String): Seq[Päivämääräväli] = {
    main.getPerusopetuksenAikavälitIlmanKäyttöoikeustarkistusta(tallennettavaOpiskeluoikeus, oppijaOid)
  }

  def onLukuvuosimaksuRahoitteisiaOpiskeluoikeuksiaIlmanKäyttöoikeustarkistusta(tallennettavaOpiskeluoikeus: Option[KoskeenTallennettavaOpiskeluoikeus], oppijaOid: String): Boolean = {
    main.onLukuvuosimaksuRahoitteisiaOpiskeluoikeuksiaIlmanKäyttöoikeustarkistusta(tallennettavaOpiskeluoikeus, oppijaOid)
  }

  def getLukionOpiskeluoikeuksienAlkamisajatIlmanKäyttöoikeustarkistusta(
    oppijaOid: String,
    muutettavanOpiskeluoikeudenOid: Option[String]
  ): Seq[LocalDate] =
  {
    main.getLukionMuidenOpiskeluoikeuksienAlkamisajatIlmanKäyttöoikeustarkistusta(
      oppijaOid,
      muutettavanOpiskeluoikeudenOid
    )
  }

  def getKoulutusmuodonAlkamisajatIlmanKäyttöoikeustarkistusta(
    oppijaOid: String,
    koulutusmuoto: String
  ): Map[Opiskeluoikeus.Oid, LocalDate] = {
    main.getKoulutusmuodonAlkamisajatIlmanKäyttöoikeustarkistusta(oppijaOid, koulutusmuoto)
  }

  def getOppijaOidsForOpiskeluoikeus(opiskeluoikeusOid: String)(implicit user: KoskiSpecificSession): Either[HttpStatus, List[Oid]] =
    main.getOppijaOidsForOpiskeluoikeus(opiskeluoikeusOid)

  def getMasterOppijaOidForOpiskeluoikeus(opiskeluoikeusOid: String)(implicit user: KoskiSpecificSession): Either[HttpStatus, Oid] =
    main.getMasterOppijaOidForOpiskeluoikeus(opiskeluoikeusOid)

  def merkitseSuoritusjakoTehdyksiIlmanKäyttöoikeudenTarkastusta(opiskeluoikeusOid: String) =
    main.merkitseSuoritusjakoTehdyksiIlmanKäyttöoikeudenTarkastusta(opiskeluoikeusOid)

  def suoritusjakoTehtyIlmanKäyttöoikeudenTarkastusta(opiskeluoikeusOid: String): Boolean =
    main.suoritusjakoTehtyIlmanKäyttöoikeudenTarkastusta(opiskeluoikeusOid)

  def puraLähdejärjestelmäkytkentä
    (opiskeluoikeusOid: String, henkilöRepostory: HenkilöRepository)
    (implicit user: KoskiSpecificSession)
  : Either[HttpStatus, CreateOrUpdateResult] =
    for {
      opiskeluoikeusRow <- findByOid(opiskeluoikeusOid)
      _hasAccess        <- Either.cond(
                            user.hasLähdejärjestelmäkytkennänPurkaminenAccess(
                              opiskeluoikeusRow.oppilaitosOid,
                              opiskeluoikeusRow.koulutustoimijaOid
                            ),
                            (),
                            KoskiErrorCategory.notFound.opiskeluoikeuttaEiLöydyTaiEiOikeuksia()
                           )
      opiskeluoikeus    <- Right(opiskeluoikeusRow.toOpiskeluoikeusUnsafe)
      _voiPurkaa        <- LahdejarjestelmakytkennanPurkaminenValidation.validatePurkaminen(opiskeluoikeus).toEither
      newOo             <- purettuOpiskeluoikeus(opiskeluoikeus)
      result            <- createOrUpdate(
                            UnverifiedHenkilöOid(opiskeluoikeusRow.oppijaOid, henkilöRepostory),
                            newOo,
                            allowUpdate = true,
                            skipValidations = true
                          )
    } yield result

  private def purettuOpiskeluoikeus(oo: KoskeenTallennettavaOpiskeluoikeus): Either[HttpStatus, KoskeenTallennettavaOpiskeluoikeus] = {
    import mojave._
    oo match {
      case p: LähdejärjestelmäkytkentäPurettavissa =>
        val opiskeluoikeusL = shapeless.lens[KoskeenTallennettavaOpiskeluoikeus]
        val lähdejärjestelmäIdL = opiskeluoikeusL.field[Option[LähdejärjestelmäId]]("lähdejärjestelmänId")
        val lähdejärjestelmäkytkentäPurettuL = opiskeluoikeusL.field[Option[LähdejärjestelmäkytkennänPurkaminen]]("lähdejärjestelmäkytkentäPurettu")

        val oo2 = lähdejärjestelmäIdL.set(p)(None)
        val oo3 = lähdejärjestelmäkytkentäPurettuL.set(oo2)(Some(LähdejärjestelmäkytkennänPurkaminen(LocalDateTime.now())))

        Right(oo3)
      case _ =>
        Left(KoskiErrorCategory.forbidden.lähdejärjestelmäkytkennänPurkaminenEiSallittu("Lähdejärjestelmäkytkentää ei voi purkaa tälle opiskeluoikeustyypille"))
    }
  }
}
