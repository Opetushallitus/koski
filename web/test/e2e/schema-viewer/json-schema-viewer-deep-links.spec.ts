import { expect, nodeText, test } from './schema-viewer-base'

type JsvNode = {
  isReal?: boolean
  children?: JsvNode[] | null
  _children?: JsvNode[] | null
}

type JsvWindow = {
  JSV: { resolveNodePath: (path: string) => JsvNode | null }
}

const viewer = (hash: string, schema = 'migri-oppija-schema.json') =>
  `/koski/json-schema-viewer/?schema=${schema}#viewer-page?${hash}`

// Migrin opiskeluoikeudet ovat tyypeittäin anyOf-haaroja; polut nimeävät ammatillisen haaran.
const ammatillinen = 'opiskeluoikeudet.Migri ammatillinen opiskeluoikeus'


test.describe('JSON Schema Viewer deep links', () => {
  test('v= nimipolulla avaa ja valitsee solmun', async ({ page }) => {
    await page.goto(viewer('v=opiskeluoikeudet.lisätiedot.koulutusvienti'))

    const node = nodeText(page, 'koulutusvienti')
    await expect(node).toBeVisible()
    await expect(node.locator('..')).toHaveClass(/focus/)
  })

  test('v= vanhalla indeksipolulla toimii edelleen', async ({ page }) => {
    await page.goto(viewer('v=1-0-0'))

    await expect(page.locator('.node.focus text')).toHaveText(
      /^Migri .*opiskeluoikeus/
    )
  })

  test('nimipolku voi nimetä anyOf-haaran', async ({ page }) => {
    await page.goto(
      viewer(`v=${ammatillinen}.lisätiedot.koulutusvienti`)
    )

    await expect(nodeText(page, 'koulutusvienti').locator('..')).toHaveClass(
      /focus/
    )
  })

  test('open= avaa useita polkuja', async ({ page }) => {
    await page.goto(
      viewer(`open=${ammatillinen}.tila.opiskeluoikeusjaksot,henkilö`)
    )

    await expect(nodeText(page, 'alku')).toBeVisible()
    await expect(nodeText(page, 'hetu')).toBeVisible()
    await expect(nodeText(page, 'koulutusvienti')).toHaveCount(0)
  })

  test('mark= korostaa solmut ja avaa niiden vanhemmat', async ({ page }) => {
    await page.goto(
      viewer(
        `mark=opiskeluoikeudet.lisätiedot.koulutusvienti,${ammatillinen}.tila.opiskeluoikeusjaksot`
      )
    )

    const marked = page.locator('svg#jsv-tree g.node.marked')
    await expect(marked).toHaveCount(2)
    await expect(nodeText(page, 'koulutusvienti')).toBeVisible()
    await expect(nodeText(page, 'alku')).toHaveCount(0)
    await expect(
      page.locator('#legend-items text:text-is("Highlighted")')
    ).toBeAttached()
  })

  test('v= yksin avaa info-paneelin', async ({ page }) => {
    await page.goto(viewer('v=opiskeluoikeudet.lisätiedot.koulutusvienti'))

    await expect(page.locator('#info-panel')).toHaveClass(/ui-panel-open/)
  })

  test('mark= pitää info-paneelin kiinni myös v=:n kanssa', async ({
    page
  }) => {
    await page.goto(
      viewer(
        'mark=opiskeluoikeudet.lisätiedot.koulutusvienti,henkilö.hetu&v=opiskeluoikeudet.lisätiedot.koulutusvienti'
      )
    )

    await expect(nodeText(page, 'koulutusvienti')).toBeVisible()
    await expect(page.locator('#info-panel')).not.toHaveClass(/ui-panel-open/)
  })

  test('oneOf-haaran voi valita nimen alkuosalla', async ({ page }) => {
    await page.goto(
      viewer('mark=opiskeluoikeudet.Aikuisten.oid', 'koski-oppija-schema.json')
    )

    // Koko Koski-skeeman kylmä lataus kestää paikallisestikin ~3,5 s, joten
    // CI:llä expectin 5 s:n oletusaikakatkaisu ei riitä.
    await expect(page.locator('#loading')).toBeHidden({ timeout: 20_000 })

    const marked = page.locator('svg#jsv-tree g.node.marked')
    await expect(marked).toHaveCount(1)
    await expect(marked.locator('text')).toHaveText(/^oid/)
    await expect(
      nodeText(page, 'Aikuisten perusopetuksen opiskeluoikeus\\{ \\}')
    ).toBeVisible()
  })

  test('nimeämätön oneOf-haara merkitsee osuman kaikista haaroista', async ({
    page
  }) => {
    await page.goto(
      viewer('mark=opiskeluoikeudet.oid', 'ytl-oppija-schema.json')
    )

    await expect(page.locator('#loading')).toBeHidden()
    const branchCount = await page.evaluate((): number => {
      const jsv = (window as unknown as JsvWindow).JSV
      const n = jsv.resolveNodePath('opiskeluoikeudet')
      if (n === null) {
        return 0
      }
      let kids = n.children || n._children || []
      while (kids.length === 1 && !kids[0].isReal) {
        kids = kids[0].children || kids[0]._children || []
      }
      return kids.length
    })
    expect(branchCount).toBeGreaterThan(1)
    await expect(page.locator('svg#jsv-tree g.node.marked')).toHaveCount(
      branchCount
    )
  })

  test('hashin muutos päivittää näkymän ilman uudelleenlatausta', async ({
    page
  }) => {
    await page.goto(viewer('mark=opiskeluoikeudet.lisätiedot.koulutusvienti'))
    await expect(nodeText(page, 'koulutusvienti')).toBeVisible()

    await page.evaluate(() => {
      window.location.hash = '#viewer-page?mark=henkilö.hetu'
    })

    const marked = page.locator('svg#jsv-tree g.node.marked')
    await expect(marked).toHaveCount(1)
    await expect(marked.locator('text')).toHaveText(/^hetu/)
    await expect(nodeText(page, 'koulutusvienti')).toHaveCount(0)
  })

  test('open= keskittää näkymän avattuun solmuun myös hashin vaihtuessa', async ({
    page
  }) => {
    await page.goto(viewer('open=henkilö'))
    await expect(nodeText(page, 'hetu')).toBeVisible()

    await page.evaluate(() => {
      window.location.hash =
        '#viewer-page?open=opiskeluoikeudet.Migri ammatillinen opiskeluoikeus.suoritukset.osasuoritukset.osasuoritukset.tunnustettu'
    })

    // Solmut animoituvat juuren kohdalta paikoilleen, joten odotetaan liikkeen päättymistä.
    // (toBeInViewport ei toimi luotettavasti SVG:n sisäisille elementeille.)
    const viewport = page.viewportSize()!
    let previous = ''
    await expect
      .poll(async () => {
        const box = await nodeText(page, 'selite').boundingBox()
        const current = JSON.stringify(box)
        const settled = current === previous
        previous = current
        if (!box || !settled) return 'moving'
        const inside =
          box.x >= 0 &&
          box.y >= 0 &&
          box.x + box.width <= viewport.width &&
          box.y + box.height <= viewport.height
        return inside ? 'inside viewport' : 'outside viewport'
      })
      .toBe('inside viewport')
  })

  test('tuntematon polku ohitetaan hiljaisesti', async ({ page }) => {
    await page.goto(
      viewer(
        'mark=opiskeluoikeudet.eiolemassa,opiskeluoikeudet.lisätiedot.koulutusvienti'
      )
    )

    await expect(page.locator('svg#jsv-tree g.node.marked')).toHaveCount(1)
    await expect(nodeText(page, 'koulutusvienti')).toBeVisible()
  })

  test('jakolinkki korostaa kohdesolmun latauksessa ja uudelleenlatauksessa', async ({
    page
  }) => {
    await page.goto(viewer('v=opiskeluoikeudet.lisätiedot.koulutusvienti'))

    const selectedNode = nodeText(page, 'koulutusvienti').locator('..')
    await expect(selectedNode).toHaveClass(/focus/)

    const shareLink = page.locator('#share-link')
    await expect(shareLink).toBeVisible()
    await expect(shareLink).toHaveAttribute(
      'href',
      /#viewer-page\?mark=opiskeluoikeudet\.Migri%20ammatillinen%20opiskeluoikeus\.lis%C3%A4tiedot\.koulutusvienti$/
    )
    const generatedUrl = (await shareLink.getAttribute('href'))!
    expect(new URL(generatedUrl).search).toBe(
      '?schema=migri-oppija-schema.json'
    )

    // Avaa linkki uutena sivuna, kuten linkin vastaanottaja.
    await page.goto('about:blank')
    await page.goto(generatedUrl)
    await expect(page.locator('#loading')).toBeHidden()
    const markedNode = nodeText(page, 'koulutusvienti').locator('..')
    await expect(markedNode).toHaveClass(/marked/)
    await expect(page.locator('.node.focus')).toHaveCount(0)

    await page.reload()
    await expect(page.locator('#loading')).toBeHidden()
    await expect(markedNode).toHaveClass(/marked/)
    await expect(page.locator('.node.focus')).toHaveCount(0)
  })
})
