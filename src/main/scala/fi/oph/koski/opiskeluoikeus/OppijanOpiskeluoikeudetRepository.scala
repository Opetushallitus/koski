package fi.oph.koski.opiskeluoikeus

import fi.oph.koski.db.PostgresDriverWithJsonSupport.plainAPI._
import fi.oph.koski.db.{DB, QueryMethods, SQLHelpers}
import fi.oph.koski.history.RawOpiskeluoikeusData
import slick.jdbc.GetResult

import java.sql.Timestamp
import java.time.Instant

// Oppijoiden opiskeluoikeudet master-oidin kautta kaikilta linkitetyiltä henkilöiltä, luovutusrajapintojen käyttöön.
class OppijanOpiskeluoikeudetRepository(val db: DB) extends QueryMethods {

  // Jos muuttuneetJälkeen on annettu, master-oppijan kaikki opiskeluoikeudet palautetaan, kun yksikin niistä on muuttunut
  // sen jälkeen tai oppijalla on linkitettyjä henkilöitä.
  def find(
    oppijaMasterOids: Seq[String],
    koulutusmuodot: Option[Seq[String]] = None,
    sisällytäMitätöidyt: Boolean = false,
    muuttuneetJälkeen: Option[Instant] = None
  ): Seq[OppijanOpiskeluoikeusRow] = {
    val aikaleima = muuttuneetJälkeen.map(Timestamp.from)

    runDbSync(SQLHelpers.concatMany(
      Some(sql"""
with
  haettu_oppija as (
    select
      oid as oppija_oid,
      coalesce(master_oid, oid) as oppija_master_oid
    from henkilo
    where henkilo.oid = any($oppijaMasterOids) or henkilo.master_oid = any($oppijaMasterOids)
  )
  , linkitetty as (
    select
      distinct haettu_oppija.oppija_master_oid
    from
      haettu_oppija
      inner join haettu_oppija h2 on h2.oppija_master_oid = haettu_oppija.oppija_master_oid and h2.oppija_master_oid <> h2.oppija_oid
  )
  , opiskeluoikeus_kaikki as (
    select
      haettu_oppija.oppija_master_oid,
      oid as opiskeluoikeus_oid,
      versionumero,
      aikaleima,
      mitatoity,
      case
        when $aikaleima::timestamptz is null then true
        when linkitetty.oppija_master_oid is not null then true
        else $aikaleima::timestamptz < aikaleima
      end palauta,
      data
    from
      opiskeluoikeus
      join haettu_oppija on haettu_oppija.oppija_oid = opiskeluoikeus.oppija_oid
      left join linkitetty on linkitetty.oppija_master_oid = haettu_oppija.oppija_master_oid
    where true
"""),
      koulutusmuodot.map(tyypit => sql" and opiskeluoikeus.koulutusmuoto = any($tyypit)"),
      Option.when(!sisällytäMitätöidyt)(sql" and mitatoity = false"),
      Some(sql"""
  )
  , opiskeluoikeus_palautettavat as (
    select
      distinct on (opiskeluoikeus_kaikki.opiskeluoikeus_oid) opiskeluoikeus_kaikki.opiskeluoikeus_oid "opiskeluoikeusOid",
      opiskeluoikeus_kaikki.oppija_master_oid as "masterOppijaOid",
      opiskeluoikeus_kaikki.versionumero,
      opiskeluoikeus_kaikki.aikaleima,
      opiskeluoikeus_kaikki.mitatoity as "mitätöity",
      case
        when $aikaleima::timestamptz is null then false
        when opiskeluoikeus_kaikki.mitatoity then $aikaleima::timestamptz < opiskeluoikeus_kaikki.aikaleima
        else false
      end "mitätöityAikaleimanJälkeen",
      opiskeluoikeus_kaikki.data,
      opiskeluoikeus_kaikki.opiskeluoikeus_oid
    from
      opiskeluoikeus_kaikki
      inner join opiskeluoikeus_kaikki o2 on o2.oppija_master_oid = opiskeluoikeus_kaikki.oppija_master_oid and o2.palauta is true
  )
select
  "opiskeluoikeusOid",
  "masterOppijaOid",
  versionumero,
  aikaleima,
  "mitätöity",
  "mitätöityAikaleimanJälkeen",
  data
from opiskeluoikeus_palautettavat
order by "masterOppijaOid", opiskeluoikeus_oid
""")
    ).as[OppijanOpiskeluoikeusRow])
  }

  def hasOpiskeluoikeuksia(oppijaMasterOid: String): Boolean =
    runDbSync(sql"""
select exists(
  select 1
  from opiskeluoikeus
  join henkilo on henkilo.oid = opiskeluoikeus.oppija_oid
  where (henkilo.oid = $oppijaMasterOid or henkilo.master_oid = $oppijaMasterOid)
    and mitatoity = false
)
""".as[Boolean]).headOption.getOrElse(false)

  private implicit def getOppijanOpiskeluoikeusRow: GetResult[OppijanOpiskeluoikeusRow] = GetResult(r =>
    OppijanOpiskeluoikeusRow(
      masterOppijaOid = r.rs.getString("masterOppijaOid"),
      mitätöity = r.rs.getBoolean("mitätöity"),
      mitätöityAikaleimanJälkeen = r.rs.getBoolean("mitätöityAikaleimanJälkeen"),
      raw = RawOpiskeluoikeusData(
        data = r.getJson("data"),
        oid = r.rs.getString("opiskeluoikeusOid"),
        versionumero = r.rs.getInt("versionumero"),
        aikaleima = r.rs.getTimestamp("aikaleima")
      )
    )
  )
}

case class OppijanOpiskeluoikeusRow(
  masterOppijaOid: String,
  mitätöity: Boolean,
  mitätöityAikaleimanJälkeen: Boolean,
  raw: RawOpiskeluoikeusData
)
