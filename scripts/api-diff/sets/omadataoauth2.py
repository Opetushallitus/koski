"""OmaData OAuth2: the consent flow and the resource server for every mock hetu and scope.

Per oppija: mock citizen login, consent (authorize) with PKCE, token exchange with the client's mTLS
certificate, and the resource server response: once for each OPISKELUOIKEUDET_* scope, once for each
HENKILOTIEDOT_* scope on its own, and through the narrower client. One oppija also gets the error cases.

Codes, tokens and error ids are random, so the redirect is recorded as its parameters without the code,
and normalize() blanks the rest.
"""
import base64
import hashlib
import re
import secrets
import urllib.parse

KAIKKI = "oauth2kaikkiclient"
SUPPEA = "oauth2client"  # only SUORITETUT_TUTKINNOT, NIMI and SYNTYMAAIKA
REDIRECT_URI = "/koski/omadata-oauth2/debug-post-response"
ESIMERKKI_HETU = "010101-123N"

OPISKELUOIKEUDET = [
    "OPISKELUOIKEUDET_SUORITETUT_TUTKINNOT",
    "OPISKELUOIKEUDET_AKTIIVISET_JA_PAATTYNEET_OPINNOT",
    "OPISKELUOIKEUDET_KAIKKI_TIEDOT",
    "OPISKELUOIKEUDET_KAIKKI_TIEDOT_JA_VALINTATIEDOT",
]
HENKILOTIEDOT = [
    "HENKILOTIEDOT_NIMI",
    "HENKILOTIEDOT_SYNTYMAAIKA",
    "HENKILOTIEDOT_HETU",
    "HENKILOTIEDOT_OPPIJANUMERO",
    "HENKILOTIEDOT_KAIKKI_TIEDOT",
]


def varmenne(cn):
    return {
        "x-amzn-mtls-clientcert-subject": f"CN={cn}",
        "x-amzn-mtls-clientcert-serial-number": "123",
        "x-amzn-mtls-clientcert-issuer": "CN=mock-issuer",
        "X-Forwarded-For": "0.0.0.0",
    }


def pkce():
    verifier = base64.urlsafe_b64encode(secrets.token_bytes(32)).rstrip(b"=").decode()
    challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).rstrip(b"=").decode()
    return challenge, verifier


def login(api, key, hetu):
    r = api.call(key, "GET", "cas/oppija", {"hetu": hetu, "security": "mock"})
    cookies = [c.split(";")[0] for c in r["headers"].get_all("Set-Cookie") or [] if c.startswith("koskiOppija")]
    return {"Cookie": cookies[0]} if cookies else None


def redirect_params(location):
    """The parameters the redirect carries: base64url in the last path segment, or a plain query string."""
    if not location:
        return None
    url = urllib.parse.urlparse(location)
    target = dict(urllib.parse.parse_qsl(url.query)).get("target")  # logout before the redirect
    last = urllib.parse.urlparse(target).path if target else url.path
    last = last.rstrip("/").split("/")[-1]
    try:
        decoded = base64.urlsafe_b64decode(last + "=" * (-len(last) % 4)).decode()
        if "=" in decoded:
            return {"to": urllib.parse.urlparse(target or location).path.rsplit("/", 1)[0],
                    **dict(urllib.parse.parse_qsl(decoded))}
    except ValueError:
        pass
    return {"location": location}


def authorize(api, key, cookie, client, scope, challenge):
    query = urllib.parse.urlencode({
        "client_id": client, "response_type": "code", "response_mode": "form_post", "redirect_uri": REDIRECT_URI,
        "code_challenge": challenge, "code_challenge_method": "S256", "state": "api-diff", "scope": scope,
    }, quote_via=urllib.parse.quote)
    r = api.call(key, "GET", f"api/omadata-oauth2/resource-owner/authorize?{query}", cookie)
    params = redirect_params(r["headers"].get("Location")) or {}
    code = params.pop("code", None)
    api.note(f"{key}/redirect", {**params, "code": "<code>" if code else None})
    return code


def token(api, key, client, code, verifier):
    body = urllib.parse.urlencode({"grant_type": "authorization_code", "code": code, "code_verifier": verifier,
                                   "client_id": client, "redirect_uri": REDIRECT_URI})
    r = api.call(key, "POST", "api/omadata-oauth2/authorization-server", varmenne(client), body,
                 "application/x-www-form-urlencoded")
    return r["body"].get("access_token") if isinstance(r["body"], dict) else None


def resource(api, key, client, access_token):
    api.call(key, "POST", "api/omadata-oauth2/resource-server",
             {**varmenne(client), "Authorization": f"Bearer {access_token}"})


def flow(api, key, cookie, client, scope):
    """Consent, token and data for one scope. Returns the code and verifier for the error cases."""
    challenge, verifier = pkce()
    code = authorize(api, f"{key}/authorize", cookie, client, scope, challenge)
    if code:
        access_token = token(api, f"{key}/token", client, code, verifier)
        if access_token:
            resource(api, f"{key}/data", client, access_token)
    return code, verifier


def run(api, ctx):
    for h in ctx["hetut"]:
        cookie = login(api, f"login/{h}", h)
        if not cookie:
            continue
        for oo in OPISKELUOIKEUDET:
            flow(api, f"{oo}/{h}", cookie, KAIKKI, f"{oo} HENKILOTIEDOT_KAIKKI_TIEDOT")
        for ht in HENKILOTIEDOT[:-1]:
            flow(api, f"henkilotiedot/{ht}/{h}", cookie, KAIKKI, f"OPISKELUOIKEUDET_SUORITETUT_TUTKINNOT {ht}")
        flow(api, f"suppea/sallittu/{h}", cookie, SUPPEA,
             "OPISKELUOIKEUDET_SUORITETUT_TUTKINNOT HENKILOTIEDOT_NIMI HENKILOTIEDOT_SYNTYMAAIKA")
        flow(api, f"suppea/liian-laaja/{h}", cookie, SUPPEA, "OPISKELUOIKEUDET_KAIKKI_TIEDOT HENKILOTIEDOT_HETU")

    # Protocol errors do not depend on the oppija's data.
    h = ESIMERKKI_HETU
    cookie = login(api, f"login-2/{h}", h)
    flow(api, f"virhe/kaksi-opiskeluoikeusscopea/{h}", cookie, KAIKKI,
         "OPISKELUOIKEUDET_KAIKKI_TIEDOT OPISKELUOIKEUDET_SUORITETUT_TUTKINNOT HENKILOTIEDOT_NIMI")
    flow(api, f"virhe/ei-henkilotietoja/{h}", cookie, KAIKKI, "OPISKELUOIKEUDET_KAIKKI_TIEDOT")
    flow(api, f"virhe/tuntematon-scope/{h}", cookie, KAIKKI, "OPISKELUOIKEUDET_KAIKKI_TIEDOT HENKILOTIEDOT_NIMI FOO")
    authorize(api, f"virhe/tuntematon-client/{h}", cookie, "eiolemassa", "OPISKELUOIKEUDET_KAIKKI_TIEDOT HENKILOTIEDOT_NIMI",
              pkce()[0])
    authorize(api, f"virhe/ei-kirjautumista/{h}", {}, KAIKKI, "OPISKELUOIKEUDET_KAIKKI_TIEDOT HENKILOTIEDOT_NIMI",
              pkce()[0])

    # A failed token request invalidates the code, so each failure gets a code of its own.
    scope = "OPISKELUOIKEUDET_KAIKKI_TIEDOT HENKILOTIEDOT_NIMI"
    challenge, verifier = pkce()
    code = authorize(api, f"virhe/token/vaara-verifier/{h}/authorize", cookie, KAIKKI, scope, challenge)
    token(api, f"virhe/token/vaara-verifier/{h}/token", KAIKKI, code, pkce()[1])
    token(api, f"virhe/token/vaara-verifier/{h}/token-sitten-oikea", KAIKKI, code, verifier)
    challenge, verifier = pkce()
    code = authorize(api, f"virhe/token/vaara-client/{h}/authorize", cookie, KAIKKI, scope, challenge)
    token(api, f"virhe/token/vaara-client/{h}/token", SUPPEA, code, verifier)
    challenge, verifier = pkce()
    code = authorize(api, f"virhe/token/koodi-uudelleen/{h}/authorize", cookie, KAIKKI, scope, challenge)
    access_token = token(api, f"virhe/token/koodi-uudelleen/{h}/token", KAIKKI, code, verifier)
    resource(api, f"virhe/data/vaara-client/{h}", SUPPEA, access_token)
    token(api, f"virhe/token/koodi-uudelleen/{h}/token-uudelleen", KAIKKI, code, verifier)
    resource(api, f"virhe/data/koodin-uudelleenkayton-jalkeen/{h}", KAIKKI, access_token)
    resource(api, f"virhe/data/tuntematon-token/{h}", KAIKKI, "eiolemassa")
    api.call(f"virhe/data/ei-tokenia/{h}", "POST", "api/omadata-oauth2/resource-server", varmenne(KAIKKI))


UUID = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
RANDOM_FIELDS = {"access_token", "expirationTime"}


def _blank(value):
    if isinstance(value, dict):
        return {k: f"<{k}>" if k in RANDOM_FIELDS else _blank(v) for k, v in value.items()}
    if isinstance(value, list):
        return [_blank(v) for v in value]
    if isinstance(value, str):
        return UUID.sub("<uuid>", value)
    return value


def normalize(key, response):
    return _blank(response)
