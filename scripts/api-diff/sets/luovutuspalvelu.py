"""Luovutuspalvelu: every partner endpoint for every mock hetu and henkilö oid.

OmaData OAuth2 is not included: its access token needs the citizen's consent flow.
"""

# HSL only answers for oppijat who have consented to HSL.
setup_sql = [
    "insert into oph.mydata_jako (oppija_oid, asiakas, voimassa_asti, aikaleima) "
    "select oid, 'hsl', date '2030-01-01', timestamptz '2026-01-01 00:00+02' from oph.henkilo on conflict do nothing",
]


def varmenne(cn):
    return {
        "x-amzn-mtls-clientcert-subject": f"CN={cn}",
        "x-amzn-mtls-clientcert-serial-number": "123",
        "x-amzn-mtls-clientcert-issuer": "CN=mock-issuer",
        "X-Forwarded-For": "0.0.0.0",
    }


def hsl_soap(hetu):
    return f"""<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:xro="http://x-road.eu/xsd/xroad.xsd" xmlns:id="http://x-road.eu/xsd/identifiers" xmlns:prod="http://docs.koski-xroad.fi/producer">
<soapenv:Header><xro:protocolVersion>4.0</xro:protocolVersion><xro:issue>issue #123</xro:issue><xro:id>ID123456</xro:id><xro:userId>123456789</xro:userId>
<xro:service id:objectType="SERVICE"><id:xRoadInstance>FI-TEST</id:xRoadInstance><id:memberClass>GOV</id:memberClass><id:memberCode>2769790-1</id:memberCode><id:subsystemCode>koski</id:subsystemCode><id:serviceCode>opintoOikeudetService</id:serviceCode><id:serviceVersion>v1</id:serviceVersion></xro:service>
<xro:client id:objectType="SUBSYSTEM"><id:xRoadInstance>FI-TEST</id:xRoadInstance><id:memberClass>GOV</id:memberClass><id:memberCode>000000-1</id:memberCode><id:subsystemCode>TestSystem</id:subsystemCode><id:subsystemCode>testService</id:subsystemCode></xro:client>
</soapenv:Header><soapenv:Body><kns1:opintoOikeudetService><kns1:hetu>{hetu}</kns1:hetu></kns1:opintoOikeudetService></soapenv:Body></soapenv:Envelope>"""


def run(api, ctx):
    hetut = ctx["hetut"]
    oids = [row[0] for row in api.query("select oid from oph.henkilo order by oid")]
    kela, migri, valvira, ytl, sdg = varmenne("kela"), varmenne("migri"), varmenne("valvira"), varmenne("ytl"), varmenne("sdg")
    suomifi, hsl = varmenne("dvv-suomifi"), varmenne("liityntapalvelin")

    kelan_opiskeluoikeudet = set()
    for h in hetut + ["123", "230305A015A"]:
        r = api.call(f"kela/hetu/{h}", "POST", "api/luovutuspalvelu/kela/hetu", kela, {"hetu": h})
        if isinstance(r["body"], dict):
            kelan_opiskeluoikeudet |= {oo["oid"] for oo in r["body"].get("opiskeluoikeudet", []) if oo.get("oid")}
        api.call(f"migri/hetu/{h}", "POST", "api/luovutuspalvelu/migri/hetu", migri, {"hetu": h})
        api.call(f"migri/hetu-yki/{h}", "POST", "api/luovutuspalvelu/migri/hetu?ykitiedot=true", migri, {"hetu": h})
        api.call(f"valvira/{h}", "GET", f"api/luovutuspalvelu/valvira/{h}", valvira)
        api.call(f"ytl/hetu/{h}", "POST", "api/luovutuspalvelu/ytl/oppijat", ytl, {"hetut": [h]})
        api.call(f"sdg/{h}", "POST", "api/luovutuspalvelu/keha/sdg/hetu", sdg, {"hetu": h})
        api.call(f"sdg-kaikki/{h}", "POST", "api/luovutuspalvelu/keha/sdg/hetu?osasuoritukset=true&valintatiedot=true", sdg, {"hetu": h})
        api.call(f"sdg-vahvistetut/{h}", "POST", "api/luovutuspalvelu/keha/sdg/hetu?osasuoritukset=true&vainVahvistetut=true", sdg, {"hetu": h})
        api.call(f"suomifi/{h}", "POST", "api/luovutuspalvelu/suomifi/rekisteritiedot", suomifi, {"hetu": h})
        api.call(f"hsl/{h}", "POST", "api/palveluvayla/hsl", hsl, hsl_soap(h), "text/xml")

    for o in oids:
        api.call(f"migri/oid/{o}", "POST", "api/luovutuspalvelu/migri/oid", migri, {"oid": o})
        api.call(f"migri/oid-yki/{o}", "POST", "api/luovutuspalvelu/migri/oid?ykitiedot=true", migri, {"oid": o})
        api.call(f"ytl/oid/{o}", "POST", "api/luovutuspalvelu/ytl/oppijat", ytl, {"oidit": [o]})

    for i in range(0, len(hetut), 100):
        chunk = hetut[i:i + 100]
        api.call(f"kela/hetut/{i}", "POST", "api/luovutuspalvelu/kela/hetut", kela, {"hetut": chunk})
        for since in ["2000-01-01T00:00:00Z", "2099-01-01T00:00:00Z"]:
            api.call(f"ytl/hetut/{i}/{since}", "POST", "api/luovutuspalvelu/ytl/oppijat", ytl,
                     {"hetut": chunk, "opiskeluoikeuksiaMuuttunutJälkeen": since})
    api.call("migri/valinta/hetut", "POST", "api/luovutuspalvelu/migri/valinta/hetut", migri, {"hetut": hetut[:50]})
    api.call("migri/valinta/oid", "POST", "api/luovutuspalvelu/migri/valinta/oid", migri, {"oids": oids[:50]})

    for oo in sorted(kelan_opiskeluoikeudet):
        r = api.call(f"kela/versiohistoria/{oo}", "GET", f"api/luovutuspalvelu/kela/versiohistoria/{oo}", kela)
        if r["status"] == 200 and isinstance(r["body"], list):
            for versio in r["body"]:
                n = versio.get("versionumero")
                api.call(f"kela/versiohistoria/{oo}/{n}", "GET", f"api/luovutuspalvelu/kela/versiohistoria/{oo}/{n}", kela)
