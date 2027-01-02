// Joga o comeco de uma run na pagina do jogo, ate a primeira batalha, e guarda uma captura de cada tela.
// Uso: node jogar.js <pasta das capturas> android          (a pagina dentro do app, num aparelho ligado por adb)
//      node jogar.js <pasta das capturas> <link> LxA       (um navegador com tela de celular, para conferir sem Android)
const { chromium, _android } = require('playwright');
const [, , folder, target, size] = process.argv;
const PACKAGE = 'com.rogueplaneswalker.game';

async function open() {
  if (target === 'android') {
    const [device] = await _android.devices();
    device.setDefaultTimeout(60000);
    const view = await device.webView({ pkg: PACKAGE });
    return { page: await view.page(), press: key => device.shell(`input keyevent ${key}`), shot: name => device.screenshot({ path: `${folder}/${name}.png` }), close: () => device.close() };
  }
  const [width, height] = size.split('x').map(Number);
  const browser = await chromium.launch();
  const context = await browser.newContext({ viewport: { width, height }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 });
  const page = await context.newPage();
  await page.goto(target);
  return { page, shot: name => page.screenshot({ path: `${folder}/${name}.png` }), close: () => browser.close() };
}

(async () => {
  const { page, shot, press, close } = await open();
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  page.setDefaultTimeout(target === 'android' ? 30000 : 10000);
  const answer = async () => {
    for (let i = 0; i < 6 && await page.locator('.rogue-ask').count(); i++) {
      await page.locator('.rogue-ask-buttons button:enabled').last().click({ timeout: 3000 }).catch(() => {});
      await page.waitForTimeout(800);
    }
  };
  await page.waitForSelector('.rogue-banner');
  await page.waitForTimeout(1500);
  await shot('1-inicio');
  await page.locator('.rogue-banner').click();
  await page.waitForSelector('.fight');
  await page.waitForTimeout(2500);
  await shot('2-personagens');
  await page.locator('.rogue-cta:visible').first().click();
  await page.waitForSelector('.rogue-ask, .rogue-tower-card.pickable');
  await page.waitForTimeout(1000);
  await answer();
  await page.waitForSelector('.rogue-tower-card.pickable');
  await page.waitForTimeout(2500);
  await shot('3-mapa');
  // Abrir de novo mostra o menu, e nao o mapa da run em andamento, que continua dali
  await page.reload();
  await page.waitForSelector('.rogue-banner');
  await page.waitForTimeout(1500);
  if (await page.locator('.rogue-tower-card').count()) throw new Error('o jogo abriu no mapa, e nao no menu');
  await shot('3-menu-com-run');
  await page.locator('.rogue-go .rogue-cta').click();
  await page.waitForSelector('.rogue-tower-card.pickable');
  await page.waitForTimeout(1500);
  const edit = page.getByRole('button', { name: /Editar deck|Edit deck/i }).first();
  await edit.click();
  await page.waitForTimeout(4000);
  await shot('4-deck');
  const pips = await page.evaluate(() => [...document.querySelectorAll('.rogue-page img')].filter(i => i.complete && !i.naturalWidth).length);
  console.log('imagens quebradas no editor:', pips);
  // O botao voltar do Android fecha o editor e deixa o jogo na tela. No navegador, a pagina e chamada direto
  const back = async () => {
    if (target === 'android') await press(4);
    else await page.evaluate(() => window.pressBack());
    await page.waitForTimeout(1500);
  };
  await back();
  if (await page.locator('.rogue-neo').count()) throw new Error('o botao voltar nao fechou o editor de deck');
  if (await page.evaluate(() => document.hidden)) throw new Error('o botao voltar saiu do jogo em vez de so fechar o editor');
  await back();
  if (!await page.locator('.rogue-banner').count()) throw new Error('o botao voltar nao foi do mapa para o menu');
  await shot('4-voltar-ao-menu');
  await page.locator('.rogue-go .rogue-cta').click();
  await page.waitForSelector('.rogue-tower-card.pickable');
  await page.waitForTimeout(800);
  // O mapa e reduzido com o zoom do CSS, e o Playwright erra a posicao dele nos navegadores de antes do Chrome 128
  await page.locator('.rogue-tower-card.pickable').first().evaluate(card => card.click());
  await page.waitForTimeout(600);
  await page.locator('.rogue-actions button').first().click();
  for (let i = 0; i < 60 && !await page.locator('#match .avatar').first().isVisible().catch(() => false); i++) {
    await page.waitForTimeout(1000);
    await answer();
  }
  await page.waitForTimeout(5000);
  await shot('5-batalha');
  const relics = await page.evaluate(async () => {
    const key = 'c:Rogue Relic - Aegis Eternal|???|1';
    for (const path of ['img?key=' + encodeURIComponent(key)]) {
      const r = await fetch(path);
      return [r.status, r.headers.get('content-type'), (await r.arrayBuffer()).byteLength];
    }
  });
  console.log('reliquia:', relics.join(' '));
  const battle = await page.locator('#match .avatar').first().isVisible();
  console.log('batalha aberta:', battle);
  if (battle) {
    // A lista do que resta no grimorio abre pela pilha, e o voltar a fecha sem sair da batalha
    await page.evaluate(() => document.querySelector('#me .zone-tile[data-zone="Library"]').click());
    await page.waitForSelector('.rest-group .card.rest', { state: 'attached' });
    await page.waitForTimeout(2500);
    await shot('6-grimorio');
    await back();
    if (await page.locator('.zone-panel').count()) throw new Error('o botao voltar nao fechou o grimorio');
    if (await page.evaluate(() => document.hidden)) throw new Error('o botao voltar saiu da batalha');
    console.log('voltar: ok');
  }
  console.log('erros da pagina:', errors.length, errors.join(' | '));
  await close();
  process.exit(errors.length || !battle ? 1 : 0);
})().catch(e => { console.log('FALHOU', e.message.split('\n').slice(0, 14).join('\n')); process.exit(1); });
