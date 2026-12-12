// Recorre el flujo de distribución y el dashboard en la app real y guarda capturas app_*.png.
async (page) => {
  const dir = 'capturas/'; // carpeta de salida (relativa al directorio desde el que se ejecuta Playwright)
  const listo = async () => { await page.waitForTimeout(150); await page.waitForFunction(() => window.__ocupado === 0, null, { timeout: 20000 }); };
  const shot = async n => { await listo(); await page.waitForTimeout(300); await page.screenshot({ path: dir + n + '.png' }); };
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto('http://localhost:8090/');
  await page.evaluate(async () => {
    const r = await fetch('/api/v1/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ correo: 'admin@sigpid.pe', clave: 'Sigpid2026!' }) });
    const { token } = await r.json();
    await fetch('/api/v1/admin/restablecer-demo', { method: 'POST', headers: { Authorization: 'Bearer ' + token } });
    sessionStorage.clear(); location.hash = '';
  });
  await page.reload(); await listo();
  await page.fill('#correo', 'admin@sigpid.pe'); await page.fill('#clave', 'mala'); await page.click('#btn-ingresar'); await listo();
  await page.fill('#correo', 'admin@sigpid.pe'); await shot('app_login');
  await page.fill('#clave', 'Sigpid2026!'); await page.click('#btn-ingresar'); await listo();
  await shot('app_dashboard');
  const errores = [];
  // flujo de distribución completo sobre el pedido que está en preparación
  await page.evaluate(() => location.hash = '#/distribucion'); await listo();
  const enPrep = page.locator('.columna:nth-child(2) .tarjeta').first();
  const numero = await enPrep.locator('code').textContent();
  await enPrep.locator('input[name=guiaRemision]').fill('T001-009001'); await enPrep.locator('button').click(); await listo();
  const f1 = await page.textContent('#flash');
  await page.locator(`.tarjeta[data-pedido="${numero}"] [data-act=transito]`).click(); await listo();
  await page.locator(`.tarjeta[data-pedido="${numero}"] input[name=receptor]`).fill('Ing. Rosa Medina');
  await page.locator(`.tarjeta[data-pedido="${numero}"] button`).click(); await listo();
  const f3 = await page.textContent('#flash');
  await shot('app_distribucion');
  // registro de pedido con stock insuficiente (vista principal del Sprint 3)
  await page.evaluate(() => location.hash = '#/pedidos'); await listo();
  await page.click('#btn-nuevo-pedido'); await listo();
  await page.selectOption('#ped-cliente', { index: 1 }); await listo();
  const f = new Date(); f.setDate(f.getDate() + 5);
  await page.fill('#ped-fecha', `${f.getFullYear()}-${String(f.getMonth() + 1).padStart(2, '0')}-${String(f.getDate()).padStart(2, '0')}`); await page.dispatchEvent('#ped-fecha', 'change'); await listo();
  for (const [cod, q] of [['BC-038', 600], ['AR-016', 250], ['BC-100', 500]]) {
    const v = await page.$eval('#ped-producto', (s, c) => [...s.options].find(o => o.text.startsWith(c)).value, cod);
    await page.selectOption('#ped-producto', v); await page.fill('#ped-cantidad', String(q)); await page.click('#btn-agregar'); await listo();
  }
  await shot('app_nuevo_pedido');
  const detalle = await page.evaluate(async n => {
    const s = JSON.parse(sessionStorage.getItem('sigpid-sesion'));
    const lista = await (await fetch('/api/v1/pedidos', { headers: { Authorization: 'Bearer ' + s.token } })).json();
    const p = lista.find(x => x.numero === n);
    return (await fetch('/api/v1/pedidos/' + p.id, { headers: { Authorization: 'Bearer ' + s.token } })).json();
  }, numero);
  return { numero, despacho: f1.trim(), entrega: f3.trim(), estadoFinal: detalle.estado, guia: detalle.guiaRemision, aTiempo: detalle.aTiempo,
           historial: detalle.historial.map(h => h.estado).join(' > '), errores };
}
