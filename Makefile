SHELL := /bin/bash

env = cloud
mvn_argline =
mvn_opts =

DOCKER_COMPOSE = docker compose
DOCKER_COMPOSE_OPTS = --force-recreate --renew-anon-volumes --build

.PHONY: help
help:
	@echo ""
	@echo "make build	- Build the whole application, ready for running or testing"
	@echo "make front	- Build front end"
	@echo "make test	- Run unit tests"
	@echo "make run	- Run previously built application in local environment"
	@echo "make docker-dbs	- Start databases with docker compose"
	@echo "make watch	- Watch for changes in webapp files"
	@echo "make watch-schema-viewer - Watch for changes in the schema viewer"
	@echo "make clean	- Remove generated build data"

.PHONY: logdir
logdir:
	@mkdir -p log

.PHONY: check-github-packages-token
check-github-packages-token:
	@if [ -z "$$KOSKI_GITHUB_PACKAGES_TOKEN" ]; then \
		echo "Environment variable KOSKI_GITHUB_PACKAGES_TOKEN not set. Check README." >&2; \
		exit 1; \
	fi

.PHONY: clean
clean:
	./mvnw clean
	rm -fr web/target

### Building the application

.PHONY: build
build: check-github-packages-token logdir
	./mvnw compile
	# Built the whole application, ready for running or testing

.PHONY: build-snapshot-image
build-snapshot-image: build
	docker build -f docker-build/Dockerfile -t local-snapshot --build-arg KOSKI_VERSION=master-SNAPSHOT .

.PHONY: front
front: logdir
	cd json-schema-viewer && pnpm install --frozen-lockfile && pnpm run build:prod
	cd web && pnpm install --frozen-lockfile && pnpm run build:prod

.PHONY: watch
watch:
	cd web && pnpm run watch

.PHONY: watch-schema-viewer
watch-schema-viewer:
	cd json-schema-viewer && pnpm run watch

.PHONY: watch-prod
watch-prod:
	NODE_ENV="'production'" make watch

.PHONY: ts-types
ts-types:
	cd web && pnpm install --frozen-lockfile && rm -rf app/types/fi && curl http://localhost:7021/types/update && pnpm exec prettier --write --cache app/types


### Running tests

.PHONY: localizationtest
localizationtest:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -DmembersOnlySuites="fi.oph.koski.inenvironmentlocalization"

.PHONY: testresults
testresults:
	less -R +`grep -n "FAILED" target/surefire-reports/koski-tests.txt|head -1|cut -d ':' -f 1` target/surefire-reports/koski-tests.txt

.PHONY: js-unit-test
js-unit-test:
	cd web && pnpm run unit-test

.PHONY: js-unit-test-watch
js-unit-test-watch:
	cd web && pnpm run unit-test-watch

.PHONY: backtest
backtest:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -DmembersOnlySuites="\
	fi.oph.koski.cache,fi.oph.koski.documentation,fi.oph.koski.editor,fi.oph.koski.environment,\
	fi.oph.koski.etk,fi.oph.koski.hakemuspalvelu,fi.oph.koski.henkilo,fi.oph.koski.luovutuspalvelu.hsl,fi.oph.koski.html,fi.oph.koski.http,\
	fi.oph.koski.integrationtest,fi.oph.koski.json,fi.oph.koski.luovutuspalvelu.kela,fi.oph.koski.koodisto,\
	fi.oph.koski.koskiuser,fi.oph.koski.localization,fi.oph.koski.cas,fi.oph.koski.log,\
	fi.oph.koski.luovutuspalvelu,fi.oph.koski.migration,fi.oph.koski.luovutuspalvelu.migri,\
	fi.oph.koski.mydata,fi.oph.koski.omaopintopolkuloki,fi.oph.koski.opensearch,\
	fi.oph.koski.opiskeluoikeus,fi.oph.koski.oppilaitos,fi.oph.koski.oppivelvollisuustieto,\
	fi.oph.koski.organisaatio,fi.oph.koski.perftest,fi.oph.koski.perustiedot,fi.oph.koski.preferences,fi.oph.koski.raportit,\
	fi.oph.koski.raportointikanta,fi.oph.koski.schedule,fi.oph.koski.schema,fi.oph.koski.servlet,\
	fi.oph.koski.sso,fi.oph.koski.sure,fi.oph.koski.supa,fi.oph.koski.tools,fi.oph.koski.turvakielto,fi.oph.koski.userdirectory,fi.oph.koski.util,\
	fi.oph.koski.valpas,fi.oph.koski.valpas.hakeutumisvalvonta,fi.oph.koski.valpas.kuntailmoitus,\
	fi.oph.koski.valpas.oppija,fi.oph.koski.valpas.oppivelvollisuudenkeskeytys,fi.oph.koski.valpas.suorittamisenvalvonta,\
	fi.oph.koski.luovutuspalvelu.valvira,fi.oph.koski.versioning,fi.oph.koski.virta,fi.oph.koski.luovutuspalvelu.sdg,fi.oph.koski.luovutuspalvelu.suomifi,fi.oph.koski.kios,fi.oph.koski.ehoks,fi.oph.koski.vtj,\
	fi.oph.koski.luovutuspalvelu.ytl,fi.oph.koski.ytr,fi.oph.koski.ytr.download,fi.oph.koski.ibis,fi.oph.koski.meta,\
	fi.oph.koski.api.misc,fi.oph.koski.api.oppijaupdate,fi.oph.koski.api.oppijavalidation,fi.oph.koski.api.suostumus,\
	fi.oph.koski.frontendvalvonta,fi.oph.koski.tiedonsiirto,\
	fi.oph.koski.typemodel,fi.oph.koski.suoritusjako,fi.oph.koski.suoritusjako.suoritetuttutkinnot,fi.oph.koski.suoritusjako.aktiivisetjapaattyneetopinnot,\
	fi.oph.koski.massaluovutus,fi.oph.koski.massaluovutus.suorituspalvelu,fi.oph.koski.omadataoauth2.unit,fi.oph.koski.omadataoauth2.e2e,\
	fi.oph.koski.kielitutkinto,fi.oph.koski.todistus,fi.oph.koski.todistus.tiedote,fi.oph.koski.ovara"

.PHONY: schematest
schematest:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -DmembersOnlySuites="fi.oph.scalaschema"

.PHONY: backtestnonmock
backtestnonmock:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -DmembersOnlySuites="fi.oph.koski.nonmockloginsecurity"

.PHONY: fronttest
fronttest:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -Dsuites="fi.oph.koski.mocha.KoskiMochaSpec"

.PHONY: integrationtest
integrationtest:
		./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -Dsuites="fi.oph.koski.e2e.KoskiFrontSpec"

# Visuaaliset regressiotestit, ks. documentation/visual-testing.md
#
# Ajetaan aina Linux-kontissa - samoin kuin CI:ssä - jotta paikallisesti
# nauhoitettu baseline-kuva kelpaa sellaisenaan CI:lle.
.PHONY: visual-test
visual-test:
	scripts/koski-visual.sh test

.PHONY: visual-update
visual-update:
	scripts/koski-visual.sh update

# Ei regressiotesti - vanha-vs-uusi-kuvavertailu TOR-2777:n lukio 2019
# -v2-editorin rakentamisen ajalle. Epäonnistuu aina tarkoituksella; avaa
# lopuksi tulostettu HTML-raportti nähdäksesi kuvat rinnakkain.
.PHONY: lukio-vertailu
lukio-vertailu:
	scripts/koski-lukio-vertailu.sh

.PHONY: omadataoauth2e2e
omadataoauth2e2e:
		./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" test -Dsuites="fi.oph.koski.omadataoauth2.e2e.OmaDataOAuth2E2ESpec"

.PHONY: test
test: backtest backtestnonmock js-unit-test fronttest

### Running application and database

.PHONY: run
run:
	./mvnw exec:java $(JAVA_OPTS) -Dexec.mainClass=fi.oph.koski.jettylauncher.JettyLauncher

# Sama API-kutsujoukko kahdelle versiolle, ks. documentation/api-diff.md. Esim. make api-diff SET=luovutuspalvelu
.PHONY: api-diff
api-diff:
	python3 scripts/api-diff/api_diff.py --set $(SET) $(if $(BASE),--base $(BASE)) $(if $(HEAD),--head $(HEAD)) $(API_DIFF_ARGS)

docker-dbs:
	${DOCKER_COMPOSE} up ${DOCKER_COMPOSE_OPTS}

docker-dbs-arm64: docker-dbs

db-docs:
	cd scripts/db-schema-docs && ./generate.sh

view-db-docs:
	npx http-serve documentation/tietokantaskeemat

### Code checks

LINT_DIRS := web json-schema-viewer valpas-web omadata-oauth2-sample/server radiator smoketests scripts/opiskeluoikeushistoria-debug

.PHONY: install-root-tools
install-root-tools:
	pnpm install --frozen-lockfile

.PHONY: install-lint-tools
install-lint-tools: install-root-tools
	@pnpm exec concurrently --group --max-processes 4 $(foreach dir,$(LINT_DIRS),"pnpm --dir $(dir) install --frozen-lockfile")

.PHONY: format
format: install-lint-tools
	@pnpm exec concurrently --group --max-processes 4 $(foreach dir,$(LINT_DIRS),"pnpm --dir $(dir) run prettier") "pnpm run prettier"

.PHONY: format-check
format-check: install-lint-tools
	@pnpm exec concurrently --group --max-processes 4 $(foreach dir,$(LINT_DIRS),"pnpm --dir $(dir) run prettier:check") "pnpm run prettier:check"

.PHONY: lint
lint: install-lint-tools
	@for dir in $(LINT_DIRS); do pnpm --dir $$dir run lint || exit 1; done
	pnpm run prettier

.PHONY: lint-check
lint-check: install-lint-tools
	@pnpm exec concurrently --group --max-processes 4 $(foreach dir,$(LINT_DIRS),"pnpm --dir $(dir) run lint:check") "pnpm run prettier:check"

.PHONY: scalafix
scalafix:
	./mvnw --batch-mode --activate-profiles scalafix exec:java@scalafix-main exec:java@scalafix-test

.PHONY: scalafix-check
scalafix-check:
	./mvnw --batch-mode --activate-profiles scalafix,scalafix-check exec:java@scalafix-main exec:java@scalafix-test

.PHONY: npm-audit
npm-audit:
	cd web && pnpm audit --audit-level high
	cd json-schema-viewer && pnpm audit --audit-level high
	cd valpas-web && pnpm audit --audit-level high
	cd smoketests && pnpm audit --audit-level high
	cd omadata-oauth2-sample/server && pnpm audit --audit-level high

.PHONY: checkdoc_validation
checkdoc_validation:
	./scripts/checkdoc_validation.sh

.PHONY: checkdoc_schema
checkdoc_schema:
	./scripts/checkdoc_schema.sh

.PHONY: checkdoc_dbdocs
checkdoc_dbdocs:
	./scripts/checkdoc_dbdocs.sh

.PHONY: mvndeps
mvndeps:
	./mvnw dependency:tree|less

.PHONY: scala-console
scala-console:
	./scripts/mvn-scala-console.sh

.PHONY: reset-raportointikanta
reset-raportointikanta:
	./scripts/local-reset-raportointikanta.sh

### Valpas

.PHONY: install-and-verify-valpas-jest-deps
install-and-verify-valpas-jest-deps:
	./scripts/install-and-verify-valpas-jest-deps.sh

.PHONY: valpas-fronttest-1
valpas-fronttest-1:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" scalatest:test -Dsuites="fi.oph.koski.frontendvalpas.jest.ValpasFrontSpec1" --batch-mode

.PHONY: valpas-fronttest-2
valpas-fronttest-2:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" scalatest:test -Dsuites="fi.oph.koski.frontendvalpas.jest.ValpasFrontSpec2" --batch-mode

.PHONY: valpas-fronttest-3
valpas-fronttest-3:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" scalatest:test -Dsuites="fi.oph.koski.frontendvalpas.jest.ValpasFrontSpec3" --batch-mode

.PHONY: valpas-fronttest-4
valpas-fronttest-4:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" scalatest:test -Dsuites="fi.oph.koski.frontendvalpas.jest.ValpasFrontSpec4" --batch-mode

.PHONY: valpas-fronttest-5
valpas-fronttest-5:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" scalatest:test -Dsuites="fi.oph.koski.frontendvalpas.jest.ValpasFrontSpec5" --batch-mode

.PHONY: valpas-fronttest-6
valpas-fronttest-6:
	./mvnw $(mvn_opts) -DargLine="$(mvn_argline)" scalatest:test -Dsuites="fi.oph.koski.frontendvalpas.jest.ValpasFrontSpec6" --batch-mode
