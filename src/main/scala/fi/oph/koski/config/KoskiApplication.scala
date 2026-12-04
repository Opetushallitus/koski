package fi.oph.koski.config

import com.typesafe.config.Config
import fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotService
import fi.oph.koski.cache.CacheManager
import fi.oph.koski.db.{KoskiDatabase, KoskiTables, RaportointiDatabaseConfig, RaportointiGenerointiDatabaseConfig, ValpasDatabaseConfig}
import fi.oph.koski.opensearch.{IndexManager, OpenSearch}
import fi.oph.koski.eperusteet.EPerusteetRepository
import fi.oph.koski.eperusteetvalidation.{EPerusteetFiller, EPerusteetLops2019Validator, EPerusteetOpiskeluoikeusChangeValidator, EPerusteisiinPerustuvaValidator}
import fi.oph.koski.executors.GlobalExecutionContext
import fi.oph.koski.fixture.{FixtureCreator, ValidationTestContext}
import fi.oph.koski.hakemuspalvelu.HakemuspalveluService
import fi.oph.koski.healthcheck.{HealthChecker, HealthMonitoring}
import fi.oph.koski.henkilo.{HenkilöRepository, Hetu, KoskiHenkilöCache, OpintopolkuHenkilöFacade}
import fi.oph.koski.history.{KoskiOpiskeluoikeusHistoryRepository, YtrOpiskeluoikeusHistoryRepository}
import fi.oph.koski.huoltaja.{HuollettavatRepository, HuoltajaServiceVtj}
import fi.oph.koski.ibis.IbisService
import fi.oph.koski.koodisto.{KoodistoCreator, KoodistoPalvelu, KoodistoViitePalvelu}
import fi.oph.koski.koskiuser._
import fi.oph.koski.massaluovutus.{MassaluovutusCleanupScheduler, MassaluovutusScheduler, MassaluovutusService}
import fi.oph.koski.localization.{KoskiLocalizationConfig, LocalizationRepository}
import fi.oph.koski.log.{AuditLog, Logging, TimedProxy}
import fi.oph.koski.luovutuspalvelu.v2clientlist.{LuovutuspalveluV2ClientListService, LuovutuspalveluV2XRoadConfigService}
import fi.oph.koski.mydata.{MyDataRepository, MyDataService}
import fi.oph.koski.omadataoauth2.{OmaDataOAuth2Repository, OmaDataOAuth2Service}
import fi.oph.koski.ovara.{OpiskelijavalintatietoConverter, OvaraClient}
import fi.oph.koski.omattiedot.HuoltajaService
import fi.oph.koski.opiskeluoikeus._
import fi.oph.koski.oppija.KoskiOppijaFacade
import fi.oph.koski.oppilaitos.OppilaitosRepository
import fi.oph.koski.organisaatio.{OrganisaatioRepository, OrganisaatioService}
import fi.oph.koski.perustiedot.{OpiskeluoikeudenPerustiedotIndexer, OpiskeluoikeudenPerustiedotRepository, PerustiedotManualSyncRepository, PerustiedotSyncRepository}
import fi.oph.koski.pulssi.{KoskiPulssi, PrometheusRepository}
import fi.oph.koski.raportointikanta.{Public, RaportointiDatabase, RaportointikantaService}
import fi.oph.koski.schedule.{KoskiScheduledTasks, PerustiedotManualSyncScheduler, PerustiedotSyncScheduler, WorkerLeaseRepository}
import fi.oph.koski.luovutuspalvelu.sdg.SdgService
import fi.oph.koski.luovutuspalvelu.kela.KelaService
import fi.oph.koski.luovutuspalvelu.migri.{MigriOppijaService, MigriService, MockMigriService, RemoteMigriService}
import fi.oph.koski.luovutuspalvelu.valvira.ValviraService
import fi.oph.koski.luovutuspalvelu.ytl.YtlService
import fi.oph.koski.luovutuspalvelu.suomifi.SuomiFiService
import fi.oph.koski.luovutuspalvelu.hsl.HslService
import fi.oph.koski.sso.{CasOppijaCreationService, CasService, KoskiSessionRepository, SSOConfig}
import fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotService
import fi.oph.koski.suoritusjako.{SuoritusjakoRepository, SuoritusjakoService}
import fi.oph.koski.suostumus.SuostumuksenPeruutusService
import fi.oph.koski.tiedonsiirto.{IPService, TiedonsiirtoService}
import fi.oph.koski.todistus.swisscomclient.{SwisscomClient, SwisscomConfig}
import fi.oph.koski.todistus.{TodistusCleanupScheduler, TodistusFeatureFlags, TodistusJobRepository, TodistusScheduler, TodistusService}
import fi.oph.koski.todistus.tiedote.{KielitutkintotodistusTiedoteRepository, KielitutkintotodistusTiedoteScheduler, KielitutkintotodistusTiedoteService, KituClient, TiedotuspalveluClient}
import fi.oph.koski.tutkinto.TutkintoRepository
import fi.oph.koski.userdirectory.DirectoryClient
import fi.oph.koski.validation.{KoskiGlobaaliValidator, KoskiValidator, ValidatingAndResolvingExtractor}
import fi.oph.koski.valpas.db.ValpasDatabase
import fi.oph.koski.valpas.hakukooste.ValpasHakukoosteService
import fi.oph.koski.valpas.kansalainen.ValpasKansalainenService
import fi.oph.koski.valpas.kuntailmoitus.ValpasKuntailmoitusService
import fi.oph.koski.valpas.localization.ValpasLocalizationConfig
import fi.oph.koski.valpas.opiskeluoikeusrepository.{ValpasOpiskeluoikeusDatabaseService, ValpasRajapäivätService}
import fi.oph.koski.valpas.oppija.{ValpasOppijaLaajatTiedotService, ValpasOppijalistatService, ValpasOppijanumerorekisteriService}
import fi.oph.koski.valpas.oppijahaku.ValpasOppijaSearchService
import fi.oph.koski.valpas.oppivelvollisuudenkeskeytys.ValpasOppivelvollisuudenKeskeytysService
import fi.oph.koski.valpas.oppivelvollisuudestavapautus.ValpasOppivelvollisuudestaVapautusService
import fi.oph.koski.valpas.rouhinta.ValpasRouhintaOppivelvollisuudenKeskeytysService
import fi.oph.koski.valpas.valpasrepository.{OpiskeluoikeusLisätiedotRepository, OppivelvollisuudenKeskeytysRepository, OppivelvollisuudenKeskeytysRepositoryService, ValpasKuntailmoitusRepository}
import fi.oph.koski.virta.{VirtaAccessChecker, VirtaClient, VirtaOpiskeluoikeusRepository}
import fi.oph.koski.ehoks.EhoksService
import fi.oph.koski.kios.KiosService
import fi.oph.koski.ytr.YoTodistusService
import fi.oph.koski.ytr.download.YtrDownloadService
import fi.oph.koski.ytr.{YtrAccessChecker, YtrClient, YtrOpiskeluoikeusRepository, YtrRepository}

import java.util.UUID
import scala.concurrent.Future

object KoskiApplication {
  def defaultConfig: Config = KoskiConfigLoader.config

  def apply: KoskiApplication = apply(defaultConfig)

  def apply(config: Config): KoskiApplication = new KoskiApplication(config)
}

class KoskiApplication(
  val config: Config,
  implicit val cacheManager: CacheManager = new CacheManager
) extends Logging with UserAuthenticationContext with GlobalExecutionContext {

  lazy val casService = new CasService(config)
  lazy val casOppijaCreationService = new CasOppijaCreationService(henkilöRepository)
  lazy val organisaatioRepository = OrganisaatioRepository(config, koodistoViitePalvelu)
  lazy val organisaatioService = new OrganisaatioService(this)
  lazy val directoryClient = DirectoryClient(config, casService)
  lazy val luovutuspalveluV2ClientListService = LuovutuspalveluV2ClientListService(config)
  lazy val luovutuspalveluV2XRoadConfigService = LuovutuspalveluV2XRoadConfigService(config)
  lazy val ePerusteet = EPerusteetRepository.apply(config)
  lazy val tutkintoRepository = TutkintoRepository(ePerusteet, koodistoViitePalvelu)
  lazy val oppilaitosRepository = OppilaitosRepository(config, organisaatioRepository)
  lazy val koodistoPalvelu = KoodistoPalvelu.apply(config)
  lazy val koodistoViitePalvelu = KoodistoViitePalvelu(koodistoPalvelu)
  lazy val validatingAndResolvingExtractor = new ValidatingAndResolvingExtractor(koodistoViitePalvelu, organisaatioRepository)
  lazy val opintopolkuHenkilöFacade = OpintopolkuHenkilöFacade(config, masterDatabase.db, hetu, fixtureCreator, perustiedotRepository, perustiedotIndexer)
  lazy val käyttöoikeusRepository = new KäyttöoikeusRepository(organisaatioRepository, directoryClient)
  lazy val masterDatabase = KoskiDatabase.master(config)
  lazy val replicaDatabase = KoskiDatabase.replica(config)
  lazy val raportointiDatabase = new RaportointiDatabase(new RaportointiDatabaseConfig(config, schema = Public))
  lazy val raportointiGenerointiDatabase = new RaportointiDatabase(new RaportointiGenerointiDatabaseConfig(config, schema = Public))
  lazy val valpasDatabase = new ValpasDatabase(new ValpasDatabaseConfig(config))
  lazy val raportointikantaService = new RaportointikantaService(this)
  lazy val virtaClient = VirtaClient(hetu, config, Some(healthMonitoring))
  lazy val ytrClient = YtrClient(config)
  lazy val ytrRepository = new YtrRepository(ytrClient, hetu)
  lazy val ytrDownloadService = new YtrDownloadService(masterDatabase.db, this)
  lazy val virtaAccessChecker = new VirtaAccessChecker(käyttöoikeusRepository)
  lazy val ytrAccessChecker = new YtrAccessChecker(käyttöoikeusRepository)
  lazy val henkilöRepository = HenkilöRepository(this)
  lazy val huollettavatRepository = HuollettavatRepository(config)
  lazy val huoltajaService = new HuoltajaService(this)
  lazy val huoltajaServiceVtj = new HuoltajaServiceVtj(henkilöRepository, huollettavatRepository)
  lazy val historyRepository = KoskiOpiskeluoikeusHistoryRepository(masterDatabase.db)
  lazy val ytrHistoryRepository = YtrOpiskeluoikeusHistoryRepository(masterDatabase.db)
  lazy val virta = TimedProxy[AuxiliaryOpiskeluoikeusRepository](VirtaOpiskeluoikeusRepository(virtaClient, oppilaitosRepository, koodistoViitePalvelu, organisaatioRepository, virtaAccessChecker, Some(validator)))
  lazy val henkilöCache = new KoskiHenkilöCache(masterDatabase.db)
  lazy val ePerusteetValidator = new EPerusteisiinPerustuvaValidator(ePerusteet, tutkintoRepository, koodistoViitePalvelu, config)
  lazy val ePerusteetChangeValidator = new EPerusteetOpiskeluoikeusChangeValidator(ePerusteet, tutkintoRepository, koodistoViitePalvelu)
  lazy val ePerusteetFiller = new EPerusteetFiller(ePerusteet, tutkintoRepository, koodistoViitePalvelu)
  lazy val ePerusteetLops2019Validator = new EPerusteetLops2019Validator(config, ePerusteet)
  lazy val possu = TimedProxy[KoskiOpiskeluoikeusRepository](new PostgresKoskiOpiskeluoikeusRepository(
    masterDatabase.db,
    new PostgresKoskiOpiskeluoikeusRepositoryActions(
      masterDatabase.db,
      oidGenerator,
      henkilöRepository.opintopolku,
      henkilöCache,
      historyRepository,
      KoskiTables.KoskiOpiskeluoikeusTable,
      organisaatioRepository,
      ePerusteetChangeValidator,
      perustiedotSyncRepository,
      config,
      validationContext,
    )
  ))
  lazy val ytrPossu = TimedProxy[YtrSavedOpiskeluoikeusRepository](new PostgresYtrOpiskeluoikeusRepository(
    masterDatabase.db,
    new PostgresYtrOpiskeluoikeusRepositoryActions(
      masterDatabase.db,
      oidGenerator,
      henkilöRepository.opintopolku,
      henkilöCache,
      ytrHistoryRepository,
      KoskiTables.YtrOpiskeluoikeusTable,
      organisaatioRepository,
      ePerusteetChangeValidator,
      config
    )
  ))
  lazy val ytr = TimedProxy[AuxiliaryOpiskeluoikeusRepository](YtrOpiskeluoikeusRepository(ytrRepository, organisaatioRepository, oppilaitosRepository, koodistoViitePalvelu, ytrAccessChecker, Some(validator), koskiLocalizationRepository))
  lazy val opiskeluoikeusRepository = new CompositeOpiskeluoikeusRepository(possu, virta, ytr, hetu)
  lazy val opiskeluoikeusQueryRepository = new OpiskeluoikeusQueryService(replicaDatabase.db)
  lazy val oppijanOpiskeluoikeudetRepository = new OppijanOpiskeluoikeudetRepository(replicaDatabase.db)
  lazy val validator: KoskiValidator = new KoskiValidator(
    organisaatioRepository,
    possu,
    henkilöRepository,
    ePerusteetValidator,
    ePerusteetLops2019Validator,
    ePerusteetFiller,
    validatingAndResolvingExtractor,
    suostumuksenPeruutusService,
    koodistoViitePalvelu,
    config,
    validationContext,
  )
  lazy val openSearch = OpenSearch(config)
  lazy val perustiedotIndexer = new OpiskeluoikeudenPerustiedotIndexer(openSearch, opiskeluoikeusQueryRepository, perustiedotSyncRepository, perustiedotManualSyncRepository)
  lazy val perustiedotRepository = new OpiskeluoikeudenPerustiedotRepository(perustiedotIndexer, opiskeluoikeusQueryRepository)
  lazy val perustiedotSyncRepository = new PerustiedotSyncRepository(masterDatabase.db)
  lazy val perustiedotManualSyncRepository = new PerustiedotManualSyncRepository(masterDatabase.db, henkilöCache)
  lazy val perustiedotSyncScheduler = new PerustiedotSyncScheduler(this)
  lazy val perustiedotManualSyncScheduler = new PerustiedotManualSyncScheduler(this)
  lazy val oppijaFacade = new KoskiOppijaFacade(henkilöRepository, opiskeluoikeusRepository, ytrPossu, historyRepository, ytrHistoryRepository, globaaliValidator, config, hetu)
  lazy val ibisService = new IbisService(this)
  lazy val suoritusjakoRepository = new SuoritusjakoRepository(masterDatabase.db)
  lazy val suoritusjakoService = new SuoritusjakoService(suoritusjakoRepository, oppijaFacade, suoritetutTutkinnotService, aktiivisetJaPäättyneetOpinnotService)
  lazy val mydataRepository = new MyDataRepository(masterDatabase.db)
  lazy val mydataService = new MyDataService(mydataRepository, this)
  lazy val sessionTimeout = SessionTimeout(config)
  lazy val koskiSessionRepository = new KoskiSessionRepository(masterDatabase.db, sessionTimeout)
  lazy val fixtureCreator = new FixtureCreator(this)
  lazy val tiedonsiirtoService = new TiedonsiirtoService(openSearch, organisaatioRepository, henkilöRepository, koodistoViitePalvelu, hetu)
  lazy val healthCheck = new HealthChecker(this)
  lazy val scheduledTasks = new KoskiScheduledTasks(this)
  lazy val ipService = new IPService(masterDatabase.db)
  lazy val prometheusRepository = PrometheusRepository(config)
  lazy val koskiPulssi = KoskiPulssi(this)
  lazy val koskiLocalizationRepository = LocalizationRepository(config, new KoskiLocalizationConfig)
  lazy val päivitetytOpiskeluoikeudetJono = new PäivitetytOpiskeluoikeudetJonoService(this)
  lazy val suoritetutTutkinnotService = new SuoritetutTutkinnotService(this)
  lazy val aktiivisetJaPäättyneetOpinnotService = new AktiivisetJaPäättyneetOpinnotService(this)
  lazy val kiosService = new KiosService(this)
  lazy val ehoksService = new EhoksService(this)
  lazy val sdgService = new SdgService(this)
  lazy val kelaService = new KelaService(this)
  lazy val migriOppijaService = new MigriOppijaService(this)
  lazy val migriService: MigriService =
    if (Environment.isMockEnvironment(config)) new MockMigriService()(this) else new RemoteMigriService()(this)
  lazy val valviraService = new ValviraService(this)
  lazy val ytlService = new YtlService(this)
  lazy val suomiFiService = new SuomiFiService(this)
  lazy val hslService = new HslService(this)
  lazy val hakemuspalveluService = new HakemuspalveluService(this)

  lazy val valpasLocalizationRepository = LocalizationRepository(config, new ValpasLocalizationConfig)
  lazy val valpasRajapäivätService = ValpasRajapäivätService(config)
  lazy val valpasOppijaLaajatTiedotService = new ValpasOppijaLaajatTiedotService(this)
  lazy val valpasOppijalistatService = new ValpasOppijalistatService(this)
  lazy val valpasHakukoosteService = ValpasHakukoosteService(this)
  lazy val valpasKansalainenService = new ValpasKansalainenService(this)
  lazy val valpasOppijanumerorekisteriService = new ValpasOppijanumerorekisteriService(this)
  lazy val valpasOppijaSearchService = new ValpasOppijaSearchService(this)
  lazy val valpasKuntailmoitusRepository = new ValpasKuntailmoitusRepository(
    valpasDatabase, validatingAndResolvingExtractor, valpasRajapäivätService, config
  )
  lazy val valpasOppivelvollisuudenKeskeytysRepositoryService = new OppivelvollisuudenKeskeytysRepositoryService(this)
  lazy val valpasOppivelvollisuudenKeskeytysService = new ValpasOppivelvollisuudenKeskeytysService(this)
  lazy val valpasOpiskeluoikeusLisätiedotRepository = new OpiskeluoikeusLisätiedotRepository(valpasDatabase, config)
  lazy val valpasKuntailmoitusService = new ValpasKuntailmoitusService(this)
  lazy val valpasOppivelvollisuudenKeskeytysRepository = new OppivelvollisuudenKeskeytysRepository(valpasDatabase, config)
  lazy val valpasOpiskeluoikeusDatabaseService = new ValpasOpiskeluoikeusDatabaseService(this)
  lazy val valpasRouhintaOppivelvollisuudenKeskeytysService = new ValpasRouhintaOppivelvollisuudenKeskeytysService(this)
  lazy val valpasOppivelvollisuudestaVapautusService = new ValpasOppivelvollisuudestaVapautusService(this)
  lazy val oidGenerator = OidGenerator(config)
  lazy val hetu = new Hetu(config.getBoolean("acceptSyntheticHetus"))
  lazy val indexManager = new IndexManager(List(perustiedotIndexer.index, tiedonsiirtoService.index))
  lazy val suostumuksenPeruutusService = SuostumuksenPeruutusService(this)
  lazy val globaaliValidator: KoskiGlobaaliValidator = new KoskiGlobaaliValidator(
    opiskeluoikeusRepository,
    valpasRajapäivätService,
    opintopolkuHenkilöFacade,
    validationContext,
    valpasOppivelvollisuudestaVapautusService,
    config
  )
  lazy val healthMonitoring: HealthMonitoring = new HealthMonitoring()
  lazy val yoTodistusService: YoTodistusService = YoTodistusService(this)
  lazy val validationContext: ValidationTestContext = new ValidationTestContext(config)
  lazy val massaluovutusService: MassaluovutusService = new MassaluovutusService(this)
  lazy val massaluovutusScheduler: MassaluovutusScheduler = new MassaluovutusScheduler(this)
  lazy val massaluovutusCleanupScheduler: MassaluovutusCleanupScheduler = new MassaluovutusCleanupScheduler(this)
  lazy val instanceId: String =
    if (Environment.isUnitTestEnvironment(config) || Environment.isLocalDevelopmentEnvironment(config)) {
      "local"
    } else {
      UUID.randomUUID().toString
    }
  lazy val workerLeaseRepository: WorkerLeaseRepository = new WorkerLeaseRepository(masterDatabase.db)

  lazy val omaDataOAuth2Repository = new OmaDataOAuth2Repository(this, masterDatabase.db)
  lazy val ovaraClient = OvaraClient(config)
  lazy val opiskelijavalintatietoConverter = new OpiskelijavalintatietoConverter(koodistoViitePalvelu)
  lazy val omaDataOAuth2Service = new OmaDataOAuth2Service(omaDataOAuth2Repository, this)

  lazy val todistusFeatureFlags = new TodistusFeatureFlags(config)
  lazy val todistusWorkerId = instanceId
  lazy val todistusService = new TodistusService(this)
  lazy val todistusRepository = new TodistusJobRepository(
    masterDatabase.db,
    todistusWorkerId,
    config
  )
  lazy val todistusScheduler: TodistusScheduler = new TodistusScheduler(this)
  lazy val todistusCleanupScheduler: TodistusCleanupScheduler = new TodistusCleanupScheduler(this)
  lazy val swisscomClient: SwisscomClient = SwisscomClient(SwisscomConfig(config))

  lazy val tiedotuspalveluClient: TiedotuspalveluClient = TiedotuspalveluClient(config)
  lazy val kituClient: KituClient = KituClient(config)
  lazy val kielitutkintotodistusTiedoteRepository = new KielitutkintotodistusTiedoteRepository(
    masterDatabase.db,
    instanceId,
    config
  )
  lazy val kielitutkintotodistusTiedoteService = new KielitutkintotodistusTiedoteService(this)
  lazy val kielitutkintotodistusTiedoteScheduler = new KielitutkintotodistusTiedoteScheduler(this)

  def init(): Future[Any] = {
    AuditLog.startHeartbeat()

    // Muut mock-toteutuksen valitsevat palvelut alustuvat servlettien mukana. Näitä ei muuten
    // alustettaisi ennen ensimmäistä käyttöä, eikä kielletty mock estäisi käynnistystä.
    SSOConfig.refuseMockLoginInCloud(config)
    prometheusRepository
    ovaraClient

    tryCatch("Koodistojen luonti") {
      if (config.getString("opintopolku.virkailija.url") != "mock") {
        KoodistoCreator(this).createAndUpdateCodesBasedOnMockData
      }
    }

    val parallels: Seq[Future[Any]] = Seq(
      Future(perustiedotIndexer.init()),
      Future(tiedonsiirtoService.init()),
      Future(koskiLocalizationRepository.init),
      Future(valpasLocalizationRepository.init)
    )

    // Init scheduled tasks only after ES indexes have been initialized:
    Future.sequence(parallels).map(_ => Future(scheduledTasks.init()))
  }
}
