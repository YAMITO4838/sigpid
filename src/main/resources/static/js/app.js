/* SIGPID – Interfaz web (capa de presentación). Consume la API REST /api/v1 con un token JWT. */
(function () {
  'use strict';

  /* ---------- estado ---------- */
  let sesion = leerSesion();
  let flash = null, prefill = {}, grafico = null, renovando = false, turno = 0;
  let borrador = nuevoBorrador();
  const filtros = { clientes: '', inventario: '', pedidos: '' };
  window.__ocupado = 0; // las pruebas automatizadas esperan a que la interfaz termine de trabajar

  function nuevoBorrador() { return { editId: null, numero: null, clienteId: '', fechaEntrega: '', items: [], propio: {} }; }
  function leerSesion() { try { return JSON.parse(sessionStorage.getItem('sigpid-sesion')); } catch { return null; } }
  function guardarSesion() { try { sesion ? sessionStorage.setItem('sigpid-sesion', JSON.stringify(sesion)) : sessionStorage.removeItem('sigpid-sesion'); } catch { /* sin almacenamiento */ } }

  /* ---------- API ---------- */
  class ErrorNegocio extends Error {}
  class SesionExpirada extends Error {}

  async function api(metodo, ruta, cuerpo) {
    window.__ocupado++;
    try {
      const r = await fetch('/api/v1' + ruta, {
        method: metodo,
        headers: { 'Content-Type': 'application/json', ...(sesion ? { Authorization: 'Bearer ' + sesion.token } : {}) },
        body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo)
      });
      const datos = r.status === 204 ? null : await r.json().catch(() => null);
      if (r.status === 401 && ruta !== '/auth/login') {
        sesion = null; guardarSesion();
        flash = { tipo: 'warning', msg: 'La sesión expiró por inactividad. Ingrese nuevamente.' };
        location.hash = '';
        throw new SesionExpirada();
      }
      if (!r.ok) throw new ErrorNegocio((datos && datos.mensaje) || 'Ocurrió un error inesperado. Intente nuevamente.');
      if (ruta !== '/auth/login' && ruta !== '/auth/renovar') renovarSiCorresponde();
      return datos;
    } finally {
      window.__ocupado--;
    }
  }

  /* El token dura 15 minutos; mientras el usuario trabaja se renueva, si deja de usar el sistema expira (RNF03). */
  function renovarSiCorresponde() {
    if (!sesion || renovando) return;
    const exp = JSON.parse(atob(sesion.token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).exp * 1000;
    if (exp - Date.now() > 10 * 60000) return;
    renovando = true;
    api('POST', '/auth/renovar').then(s => { sesion = s; guardarSesion(); }).catch(() => {}).finally(() => { renovando = false; });
  }

  /* ---------- utilidades ---------- */
  const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = n => 'S/ ' + Number(n).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const num = n => Number(n).toLocaleString('es-PE');
  const fecha = iso => iso ? new Date(iso.length === 10 ? iso + 'T00:00:00' : iso).toLocaleDateString('es-PE', { day: '2-digit', month: '2-digit', year: 'numeric' }) : '—';
  const fechaHora = iso => new Date(iso).toLocaleString('es-PE', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  const hoyISO = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
  const ESTADO = { REGISTRADO: 'Registrado', VALIDADO: 'Validado', PREPARACION: 'Preparación', DESPACHADO: 'Despachado', EN_TRANSITO: 'En tránsito', ENTREGADO: 'Entregado', ANULADO: 'Anulado' };
  const badge = e => `<span class="badge b est-${e}" data-estado="${e}">${ESTADO[e]}</span>`;
  const ROLES = ['ADMIN', 'VENDEDOR', 'ALMACEN', 'LOGISTICA', 'DISTRIBUCION', 'GERENCIA', 'CLIENTE'];
  const ROL_TXT = { ADMIN: 'Administrador', VENDEDOR: 'Vendedor', ALMACEN: 'Almacén', LOGISTICA: 'Logística', DISTRIBUCION: 'Distribución', GERENCIA: 'Gerencia', CLIENTE: 'Cliente' };
  // los mismos permisos que aplica la API con @PreAuthorize (la API es la que realmente los hace cumplir)
  const PERMISOS = { usuarios: ['ADMIN'], clientes: ['ADMIN', 'VENDEDOR'], inventario: ['ADMIN', 'ALMACEN', 'VENDEDOR'],
                     pedidos: ['ADMIN', 'VENDEDOR', 'ALMACEN'], distribucion: ['ADMIN', 'ALMACEN', 'LOGISTICA', 'DISTRIBUCION'], dashboard: ['ADMIN', 'GERENCIA'] };
  const MENU = [['dashboard', 'Dashboard gerencial', 'S5'], ['usuarios', 'Usuarios', 'S1'], ['clientes', 'Clientes', 'S1'],
                ['inventario', 'Productos e inventario', 'S2'], ['pedidos', 'Pedidos', 'S3'], ['distribucion', 'Distribución', 'S4']];
  const TITULO = { dashboard: ['Reportes y BI', 'Dashboard gerencial'], usuarios: ['Seguridad', 'Administración de usuarios'],
                   clientes: ['Comercial', 'Gestión de clientes'], inventario: ['Almacén', 'Productos e inventario'],
                   pedidos: ['Gestión de pedidos', 'Pedidos'], distribucion: ['Logística', 'Distribución y despacho'] };
  const puede = m => sesion && (PERMISOS[m] || []).includes(sesion.usuario.rol);
  const ruta = () => location.hash.replace(/^#\/?/, '').split('/');
  const val = (form, campo, def = '') => esc(prefill.form === form ? prefill.data[campo] ?? def : def);
  const opciones = (lista, sel) => lista.map(([v, t]) => `<option value="${esc(v)}"${String(v) === String(sel) ? ' selected' : ''}>${esc(t)}</option>`).join('');
  const flashHTML = () => flash ? `<div class="alert alert-${flash.tipo} py-2" id="flash" role="alert">${esc(flash.msg)}</div>` : '';
  const ok = msg => { flash = { tipo: 'success', msg }; prefill = {}; };
  const entero = v => (String(v ?? '').trim() === '' ? null : Number(v));
  function validarCantidad(c) { if (!Number.isInteger(c) || c <= 0) throw new ErrorNegocio('La cantidad debe ser un número entero mayor que cero.'); }

  /* ---------- vistas ---------- */
  function vistaLogin() {
    return `<div class="login"><form class="card shadow login-card p-4" data-form="login" autocomplete="off" novalidate>
      <div class="logo mb-2"><i>S</i> SIGPID</div>
      <p class="text-secondary">Sistema Integrado de Gestión de Pedidos, Inventarios y Distribución</p>
      ${flashHTML()}
      <div class="mb-3"><label class="form-label fw-semibold" for="correo">Correo</label><input class="form-control" id="correo" name="correo" value="${val('login', 'correo')}"></div>
      <div class="mb-3"><label class="form-label fw-semibold" for="clave">Contraseña</label><div class="input-group">
        <input class="form-control" id="clave" name="clave" type="password"><button class="btn btn-outline-secondary" type="button" data-act="verClave">Mostrar</button></div></div>
      <button class="btn btn-dark w-100" id="btn-ingresar">Ingresar</button>
      <p class="text-secondary small mt-3 mb-0">Usuarios demo: admin@, ventas@, almacen@, logistica@, gerencia@sigpid.pe · clave <code>Sigpid2026!</code></p>
    </form></div>`;
  }

  function layout(mod, contenido) {
    const [miga, titulo] = TITULO[mod] || ['', ''];
    const hoy = new Date().toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long' });
    const rol = sesion.usuario.rol;
    return `<div class="shell"><nav class="lateral" aria-label="Módulos">
      <div class="logo"><i>S</i> SIGPID</div>
      ${MENU.filter(([k]) => puede(k)).map(([k, t, sp]) => `<a href="#/${k}" class="${k === mod ? 'on' : ''}" data-menu="${k}">${t}<span>${sp}</span></a>`).join('')}
      <div class="pie">${esc(sesion.usuario.nombre)}<br><span class="opacity-50">${ROL_TXT[rol]}</span>
        <button class="btn btn-sm btn-outline-light" data-act="salir" id="btn-salir">Cerrar sesión</button>
        ${rol === 'ADMIN' ? '<button class="btn btn-sm btn-outline-light opacity-75" data-act="reset">Restablecer datos demo</button>' : ''}</div>
    </nav><div><header class="cabecera"><div><div class="migas">${miga}</div><h1>${titulo}</h1></div>
      <div class="text-secondary">${hoy} <span class="badge text-bg-danger role">${ROL_TXT[rol]}</span></div></header>
      <main class="principal">${flashHTML()}${contenido}</main></div></div>`;
  }

  const V = {};

  V.usuarios = async () => {
    const usuarios = await api('GET', '/usuarios');
    return `<div class="row g-3"><div class="col-lg-8"><div class="card p-3"><h2>Usuarios registrados <small class="text-secondary">${usuarios.length}</small></h2>
      <table class="table table-hover align-middle" id="tabla-usuarios"><thead><tr><th>Nombre</th><th>Correo</th><th>Rol</th><th>Estado</th><th class="n">Intentos</th><th></th></tr></thead><tbody>
      ${usuarios.map(u => `<tr data-correo="${esc(u.correo)}"><td>${esc(u.nombre)}</td><td>${esc(u.correo)}</td>
        <td><select class="form-select form-select-sm" data-change="rol" data-id="${u.id}" aria-label="Rol de ${esc(u.nombre)}">${opciones(ROLES.map(r => [r, ROL_TXT[r]]), u.rol)}</select></td>
        <td><span class="badge ${u.estado === 'ACTIVO' ? 'text-bg-success' : 'text-bg-danger'}">${u.estado}</span></td><td class="n">${u.intentosFallidos}</td>
        <td><button class="btn btn-sm btn-outline-secondary" data-act="estadoUsuario" data-id="${u.id}" data-activo="${u.estado !== 'ACTIVO'}">${u.estado === 'ACTIVO' ? 'Desactivar' : 'Activar'}</button></td></tr>`).join('')}
      </tbody></table></div></div>
    <div class="col-lg-4"><form class="card p-3" data-form="usuario" id="form-usuario" novalidate><h2>Registrar usuario</h2>
      <div class="mb-2"><label class="form-label" for="u-nombre">Nombre completo</label><input class="form-control" id="u-nombre" name="nombre" value="${val('usuario', 'nombre')}"></div>
      <div class="mb-2"><label class="form-label" for="u-correo">Correo</label><input class="form-control" id="u-correo" name="correo" value="${val('usuario', 'correo')}"></div>
      <div class="mb-2"><label class="form-label" for="u-clave">Contraseña (mín. 8 caracteres)</label><input class="form-control" id="u-clave" name="clave" type="password"></div>
      <div class="mb-3"><label class="form-label" for="u-rol">Rol</label><select class="form-select" id="u-rol" name="rol"><option value="">Seleccione…</option>${opciones(ROLES.map(r => [r, ROL_TXT[r]]), prefill.form === 'usuario' ? prefill.data.rol : '')}</select></div>
      <button class="btn btn-dark" id="btn-registrar-usuario">Registrar usuario</button></form></div></div>`;
  };

  V.clientes = async sub => {
    const lista = await api('GET', '/clientes?q=' + encodeURIComponent(filtros.clientes));
    const total = filtros.clientes ? (await api('GET', '/clientes')).length : lista.length;
    const sel = sub ? (await api('GET', '/clientes')).find(c => c.id === Number(sub)) : null;
    const hist = sel ? await api('GET', `/clientes/${sel.id}/pedidos`) : [];
    const campos = [['ruc', 'RUC'], ['razonSocial', 'Razón social'], ['contacto', 'Persona de contacto'], ['telefono', 'Teléfono'], ['correo', 'Correo'], ['direccion', 'Dirección fiscal']];
    return `<div class="row g-3"><div class="col-lg-8">
      <div class="card p-3"><h2>Clientes <small class="text-secondary">${lista.length} de ${total}</small></h2>
        <form class="d-flex gap-2 mb-3" data-form="buscarCliente"><input class="form-control" id="buscar-cliente" name="q" placeholder="Buscar por RUC o razón social" value="${esc(filtros.clientes)}"><button class="btn btn-outline-secondary">Buscar</button></form>
        <table class="table table-hover align-middle" id="tabla-clientes"><thead><tr><th>RUC</th><th>Razón social</th><th>Contacto</th><th>Teléfono</th><th class="n">Pedidos</th><th></th></tr></thead><tbody>
        ${lista.map(c => `<tr><td><code>${c.ruc}</code></td><td>${esc(c.razonSocial)}</td><td>${esc(c.contacto)}</td><td>${esc(c.telefono)}</td>
          <td class="n">${c.pedidos}</td><td><a href="#/clientes/${c.id}" class="btn btn-sm btn-outline-secondary">Historial</a></td></tr>`).join('') || '<tr><td colspan="6" class="vacio">Sin resultados</td></tr>'}
        </tbody></table></div>
      ${sel ? `<div class="card p-3 mt-3" id="historial-cliente"><h2>Historial de pedidos · ${esc(sel.razonSocial)} <small class="text-secondary">${hist.length} pedidos</small></h2>
        <table class="table"><thead><tr><th>Pedido</th><th>Registro</th><th>Entrega est.</th><th class="n">Total</th><th>Estado</th></tr></thead><tbody>
        ${hist.map(p => `<tr><td><a href="#/pedidos/${p.id}"><code>${p.numero}</code></a></td><td>${fecha(p.fechaRegistro)}</td><td>${fecha(p.fechaEntrega)}</td><td class="n">${money(p.total)}</td><td>${badge(p.estado)}</td></tr>`).join('') || '<tr><td colspan="5" class="vacio">El cliente aún no tiene pedidos.</td></tr>'}
        </tbody></table></div>` : ''}
    </div>
    <div class="col-lg-4"><form class="card p-3" data-form="cliente" id="form-cliente" novalidate><h2>Registrar cliente</h2>
      ${campos.map(([k, t]) => `<div class="mb-2"><label class="form-label" for="c-${k}">${t}</label><input class="form-control" id="c-${k}" name="${k}" value="${val('cliente', k)}"></div>`).join('')}
      <button class="btn btn-dark mt-2" id="btn-registrar-cliente">Registrar cliente</button></form></div></div>`;
  };

  V.inventario = async () => {
    const [lista, bajos, movs, todos] = await Promise.all([api('GET', '/productos?q=' + encodeURIComponent(filtros.inventario)),
      api('GET', '/inventario/alertas'), api('GET', '/inventario/movimientos'), api('GET', '/productos')]);
    const editar = puede('inventario') && sesion.usuario.rol !== 'VENDEDOR';
    const COLOR = { ENTRADA: 'text-bg-success', SALIDA: 'text-bg-danger', RESERVA: 'text-bg-primary', LIBERACION: 'text-bg-secondary' };
    return `${bajos.length ? `<div class="alert alert-warning py-2" id="alerta-stock">⚠ ${bajos.length} producto(s) con stock igual o menor al mínimo: ${bajos.map(b => b.codigo).join(', ')}.</div>` : ''}
    <div class="row g-3"><div class="${editar ? 'col-lg-8' : 'col-12'}"><div class="card p-3"><h2>Catálogo y stock <small class="text-secondary">${lista.length} productos</small></h2>
      <form class="d-flex gap-2 mb-3" data-form="buscarProducto"><input class="form-control" id="buscar-producto" name="q" placeholder="Buscar por código o descripción" value="${esc(filtros.inventario)}"><button class="btn btn-outline-secondary">Buscar</button></form>
      <table class="table table-hover align-middle" id="tabla-inventario"><thead><tr><th>Código</th><th>Descripción</th><th>Und.</th><th class="n">Precio</th><th class="n">Disponible</th><th class="n">Reservado</th><th class="n">Mínimo</th><th>Stock</th></tr></thead><tbody>
      ${lista.map(p => { const bajo = p.disponible <= p.minimo; return `<tr class="${bajo ? 'bajo' : ''}" data-codigo="${p.codigo}"><td><code>${p.codigo}</code></td><td>${esc(p.descripcion)}</td><td>${esc(p.unidad)}</td>
        <td class="n">${money(p.precio)}</td><td class="n" data-col="disponible">${num(p.disponible)}</td><td class="n">${num(p.reservado)}</td><td class="n">${num(p.minimo)}</td>
        <td>${bajo ? '<span class="badge b text-bg-danger">Bajo stock</span>' : '<span class="badge b text-bg-success">Suficiente</span>'}</td></tr>`; }).join('') || '<tr><td colspan="8" class="vacio">Sin resultados</td></tr>'}
      </tbody></table></div></div>
    ${editar ? `<div class="col-lg-4"><form class="card p-3" data-form="movimiento" id="form-movimiento" novalidate><h2>Registrar movimiento</h2>
        <div class="mb-2"><label class="form-label" for="m-producto">Producto</label><select class="form-select" id="m-producto" name="productoId">${opciones(todos.map(p => [p.id, `${p.codigo} — ${p.descripcion}`]), prefill.form === 'movimiento' ? prefill.data.productoId : '')}</select></div>
        <div class="row g-2 mb-2"><div class="col"><label class="form-label" for="m-tipo">Tipo</label><select class="form-select" id="m-tipo" name="tipo">${opciones([['ENTRADA', 'Entrada (ingreso)'], ['SALIDA', 'Salida']], prefill.form === 'movimiento' ? prefill.data.tipo : '')}</select></div>
          <div class="col"><label class="form-label" for="m-cantidad">Cantidad</label><input class="form-control" id="m-cantidad" name="cantidad" type="number" step="any" value="${val('movimiento', 'cantidad')}"></div></div>
        <div class="mb-3"><label class="form-label" for="m-ref">Referencia</label><input class="form-control" id="m-ref" name="referencia" placeholder="Guía de ingreso, ajuste…" value="${val('movimiento', 'referencia')}"></div>
        <button class="btn btn-dark" id="btn-movimiento">Registrar movimiento</button></form>
      <form class="card p-3 mt-3" data-form="producto" id="form-producto" novalidate><h2>Nuevo producto</h2>
        <div class="row g-2 mb-2"><div class="col"><label class="form-label" for="p-codigo">Código</label><input class="form-control" id="p-codigo" name="codigo" placeholder="AA-000" value="${val('producto', 'codigo')}"></div>
          <div class="col"><label class="form-label" for="p-unidad">Unidad</label><input class="form-control" id="p-unidad" name="unidad" value="${val('producto', 'unidad', 'Unidad')}"></div></div>
        <div class="mb-2"><label class="form-label" for="p-descripcion">Descripción</label><input class="form-control" id="p-descripcion" name="descripcion" value="${val('producto', 'descripcion')}"></div>
        <div class="row g-2 mb-2"><div class="col"><label class="form-label" for="p-categoria">Categoría</label><input class="form-control" id="p-categoria" name="categoria" value="${val('producto', 'categoria')}"></div>
          <div class="col"><label class="form-label" for="p-precio">Precio (S/)</label><input class="form-control" id="p-precio" name="precio" type="number" step="any" value="${val('producto', 'precio')}"></div></div>
        <div class="row g-2 mb-3"><div class="col"><label class="form-label" for="p-minimo">Stock mínimo</label><input class="form-control" id="p-minimo" name="minimo" type="number" step="any" value="${val('producto', 'minimo')}"></div>
          <div class="col"><label class="form-label" for="p-inicial">Stock inicial</label><input class="form-control" id="p-inicial" name="stockInicial" type="number" step="any" value="${val('producto', 'stockInicial', '0')}"></div></div>
        <button class="btn btn-dark" id="btn-producto">Registrar producto</button></form></div>` : ''}</div>
    <div class="card p-3 mt-3"><h2>Últimos movimientos</h2><table class="table" id="tabla-movimientos"><thead><tr><th>Fecha</th><th>Producto</th><th>Tipo</th><th class="n">Cantidad</th><th>Referencia</th><th>Usuario</th></tr></thead><tbody>
      ${movs.map(m => `<tr><td>${fechaHora(m.fecha)}</td><td><code>${m.codigo}</code></td><td><span class="badge ${COLOR[m.tipo]}">${m.tipo}</span></td><td class="n">${num(m.cantidad)}</td><td>${esc(m.referencia)}</td><td>${esc(m.usuario)}</td></tr>`).join('')}
    </tbody></table></div>`;
  };

  V.pedidos = sub => sub === 'nuevo' ? vistaNuevoPedido() : sub ? vistaDetallePedido(sub) : vistaListaPedidos();

  async function vistaListaPedidos() {
    const todos = await api('GET', '/pedidos');
    const lista = todos.filter(p => !filtros.pedidos || p.estado === filtros.pedidos);
    const tab = (k, t) => `<li class="nav-item"><a href="#" data-act="filtroPedidos" data-estado="${k}" class="nav-link ${filtros.pedidos === k ? 'active' : ''}">${t} (${k ? todos.filter(p => p.estado === k).length : todos.length})</a></li>`;
    const crear = ['ADMIN', 'VENDEDOR'].includes(sesion.usuario.rol);
    return `<div class="card p-3"><h2>Pedidos ${crear ? '<button class="btn btn-dark btn-sm" data-act="nuevoPedido" id="btn-nuevo-pedido">+ Nuevo pedido</button>' : ''}</h2>
      <ul class="nav nav-pills small mb-3">${tab('', 'Todos')}${Object.keys(ESTADO).map(k => tab(k, ESTADO[k])).join('')}</ul>
      <table class="table table-hover align-middle" id="tabla-pedidos"><thead><tr><th>Pedido</th><th>Cliente</th><th>Registro</th><th>Entrega est.</th><th class="n">Total</th><th>Estado</th><th></th></tr></thead><tbody>
      ${lista.map(p => `<tr><td><code>${p.numero}</code></td><td>${esc(p.cliente)}</td><td>${fecha(p.fechaRegistro)}</td><td>${fecha(p.fechaEntrega)}</td>
        <td class="n">${money(p.total)}</td><td>${badge(p.estado)}</td><td><a class="btn btn-sm btn-outline-secondary" href="#/pedidos/${p.id}">Ver</a></td></tr>`).join('') || '<tr><td colspan="7" class="vacio">No hay pedidos en este estado.</td></tr>'}
      </tbody></table></div>`;
  }

  async function vistaNuevoPedido() {
    const [clientes, productos] = await Promise.all([api('GET', '/clientes'), api('GET', '/productos')]);
    const prod = id => productos.find(p => p.id === Number(id));
    const lineas = borrador.items.map(it => {
      const p = prod(it.productoId), libre = p.disponible + (borrador.propio[it.productoId] || 0);
      return { ...it, p, libre, ok: it.cantidad <= libre, subtotal: it.cantidad * p.precio };
    });
    const faltan = lineas.filter(l => !l.ok).map(l => l.p.codigo);
    const total = lineas.reduce((a, l) => a + l.subtotal, 0);
    const cli = clientes.find(c => c.id === Number(borrador.clienteId));
    return `<div class="row g-3"><div class="col-lg-8"><div class="card p-3">
      <h2>1. Datos del pedido</h2>
      <div class="row g-2"><div class="col-md-8"><label class="form-label" for="ped-cliente">Cliente *</label><select class="form-select" id="ped-cliente" data-change="borrador" name="clienteId"><option value="">Seleccione un cliente…</option>
        ${opciones(clientes.filter(c => c.estado === 'ACTIVO').map(c => [c.id, `${c.razonSocial} · ${c.ruc}`]), borrador.clienteId)}</select></div>
        <div class="col-md-4"><label class="form-label" for="ped-fecha">Entrega estimada</label><input class="form-control" type="date" id="ped-fecha" data-change="borrador" name="fechaEntrega" min="${hoyISO()}" value="${esc(borrador.fechaEntrega)}"></div></div>
      <h2 class="mt-4">2. Productos</h2>
      <form class="row g-2 align-items-end" data-form="agregarLinea" id="form-linea" novalidate>
        <div class="col-md-7"><label class="form-label" for="ped-producto">Producto</label><select class="form-select" id="ped-producto" name="productoId">${opciones(productos.map(p => [p.id, `${p.codigo} — ${p.descripcion}`]), prefill.form === 'agregarLinea' ? prefill.data.productoId : '')}</select></div>
        <div class="col-md-3"><label class="form-label" for="ped-cantidad">Cantidad</label><input class="form-control" id="ped-cantidad" name="cantidad" type="number" step="any" value="${val('agregarLinea', 'cantidad')}"></div>
        <div class="col-md-2"><button class="btn btn-dark w-100" id="btn-agregar">Agregar</button></div></form>
      <table class="table align-middle mt-3" id="tabla-lineas"><thead><tr><th>Producto</th><th class="n">Cantidad</th><th class="n">Disponible</th><th class="n">Subtotal</th><th>Stock</th><th></th></tr></thead><tbody>
      ${lineas.map((l, i) => `<tr class="${l.ok ? '' : 'bajo'}" data-codigo="${l.p.codigo}"><td><code>${l.p.codigo}</code> ${esc(l.p.descripcion)}</td><td class="n">${num(l.cantidad)}</td><td class="n">${num(l.libre)}</td>
        <td class="n">${money(l.subtotal)}</td><td>${l.ok ? '<span class="badge text-bg-success">● Suficiente</span>' : '<span class="badge text-bg-danger">● Insuficiente</span>'}</td>
        <td><button class="btn btn-sm btn-outline-secondary" data-act="quitarLinea" data-i="${i}">Quitar</button></td></tr>`).join('') || '<tr><td colspan="6" class="vacio">Agregue productos al pedido.</td></tr>'}
      </tbody></table></div></div>
    <div class="col-lg-4"><div class="card p-3 resumen" id="resumen"><h2>Resumen</h2>
      <div><span class="text-secondary">N.° de pedido</span><code id="ped-numero">${borrador.numero || 'Se asigna al registrar'}</code></div>
      <div><span class="text-secondary">Cliente</span><b class="text-end">${cli ? esc(cli.razonSocial) : '—'}</b></div>
      <div><span class="text-secondary">Ítems</span><b>${lineas.length}</b></div>
      <div class="total"><span>Total</span><span id="ped-total">${money(total)}</span></div>
      ${faltan.length ? `<div class="alert alert-danger py-2 mt-3 mb-0" id="alerta-stock-pedido">⚠ Stock insuficiente en: <b>${faltan.join(', ')}</b>. El pedido no puede registrarse.</div>` : ''}
      <button class="btn btn-dark w-100 mt-3" data-act="guardarPedido" id="btn-registrar-pedido" ${faltan.length ? 'disabled' : ''}>${borrador.editId ? 'Guardar cambios' : 'Registrar pedido'}</button>
      <a href="#/pedidos" class="btn btn-outline-secondary w-100 mt-2">Cancelar</a></div></div></div>`;
  }

  async function vistaDetallePedido(id) {
    const p = await api('GET', '/pedidos/' + id);
    const rol = sesion.usuario.rol;
    const TXT = { VALIDADO: 'Validar pedido', PREPARACION: 'Pasar a preparación', ANULADO: 'Anular pedido' };
    const acciones = ['VALIDADO', 'PREPARACION', 'ANULADO'].filter(e => p.accionesPermitidas.includes(e) && ['ADMIN', 'VENDEDOR', 'ALMACEN'].includes(rol));
    return `<div class="row g-3"><div class="col-lg-8"><div class="card p-3"><h2><span>Pedido <code id="det-numero">${p.numero}</code></span>${badge(p.estado)}</h2>
      <div class="resumen"><div><span class="text-secondary">Cliente</span><b>${esc(p.cliente)}</b></div>
        <div><span class="text-secondary">Registrado</span><span>${fechaHora(p.fechaRegistro)} · ${esc(p.registradoPor)}</span></div>
        <div><span class="text-secondary">Entrega estimada</span><span>${fecha(p.fechaEntrega)}</span></div>
        ${p.guiaRemision ? `<div><span class="text-secondary">Guía de remisión</span><span>${esc(p.guiaRemision)} · ${esc(p.transporte)}</span></div>` : ''}
        ${p.receptor ? `<div><span class="text-secondary">Recibido por</span><span>${esc(p.receptor)} · ${p.aTiempo ? 'a tiempo' : 'con retraso'}</span></div>` : ''}</div>
      <table class="table mt-3" id="tabla-detalle"><thead><tr><th>Producto</th><th class="n">Cantidad</th><th class="n">P. unit.</th><th class="n">Subtotal</th></tr></thead><tbody>
      ${p.detalles.map(d => `<tr><td><code>${d.codigo}</code> ${esc(d.descripcion)}</td><td class="n">${num(d.cantidad)}</td><td class="n">${money(d.precioUnitario)}</td><td class="n">${money(d.subtotal)}</td></tr>`).join('')}
      <tr><td colspan="3" class="n"><b>Total</b></td><td class="n"><b>${money(p.total)}</b></td></tr></tbody></table>
      <div class="d-flex gap-2 mt-2 flex-wrap">
        ${p.estado === 'REGISTRADO' && ['ADMIN', 'VENDEDOR'].includes(rol) ? `<button class="btn btn-outline-secondary" data-act="editarPedido" data-id="${p.id}" id="btn-modificar">Modificar</button>` : ''}
        ${acciones.map(e => `<button class="btn ${e === 'ANULADO' ? 'btn-danger' : 'btn-dark'}" data-act="estadoPedido" data-id="${p.id}" data-estado="${e}" id="btn-${e.toLowerCase()}">${TXT[e]}</button>`).join('')}
        ${!acciones.length && !['ENTREGADO', 'ANULADO'].includes(p.estado) ? '<span class="text-secondary align-self-center">El pedido continúa en el módulo de Distribución.</span>' : ''}
      </div></div></div>
    <div class="col-lg-4"><div class="card p-3"><h2>Historial de estados</h2><ul class="linea-tiempo" id="historial">
      ${p.historial.map(h => `<li>${badge(h.estado)} <b>${fechaHora(h.fecha)}</b><br><span class="text-secondary">${esc(h.usuario)}${h.observacion ? ' · ' + esc(h.observacion) : ''}</span></li>`).join('')}
    </ul></div></div></div>`;
  }

  V.distribucion = async () => {
    const [pedidos, transportes] = await Promise.all([api('GET', '/pedidos?estados=VALIDADO,PREPARACION,DESPACHADO,EN_TRANSITO,ENTREGADO'),
      api('GET', '/distribucion/transportes')]);
    const de = (...est) => pedidos.filter(p => est.includes(p.estado)).sort((a, b) => a.id - b.id);
    const rol = sesion.usuario.rol, picking = ['ADMIN', 'ALMACEN'].includes(rol);
    const tarjeta = (p, extra) => `<div class="tarjeta" data-pedido="${p.numero}"><div class="d-flex justify-content-between"><code>${p.numero}</code>${badge(p.estado)}</div>
      <div class="mt-1">${esc(p.cliente)}</div><div class="text-secondary">Entrega: ${fecha(p.fechaEntrega)} · ${money(p.total)}</div>${extra}</div>`;
    const ops = opciones(transportes.map(t => [t.id, `${t.empresa} (${t.placa})`]));
    const entregados = de('ENTREGADO').slice(-4).reverse();
    return `<div class="tablero">
      <div class="columna"><h3>Por preparar <span>${de('VALIDADO').length}</span></h3>${de('VALIDADO').map(p => tarjeta(p, picking ? `<button class="btn btn-dark btn-sm mt-2" data-act="estadoPedido" data-id="${p.id}" data-estado="PREPARACION">Iniciar picking</button>` : '')).join('')}</div>
      <div class="columna"><h3>En preparación <span>${de('PREPARACION').length}</span></h3>${de('PREPARACION').map(p => tarjeta(p, `<form data-form="despacho" data-id="${p.id}" class="mt-2" novalidate>
        <select class="form-select form-select-sm mb-1" name="transporteId" aria-label="Transporte">${ops}</select>
        <div class="input-group input-group-sm"><input class="form-control" name="guiaRemision" placeholder="Guía T001-…" aria-label="Guía de remisión"><button class="btn btn-dark">Despachar</button></div></form>`)).join('')}</div>
      <div class="columna"><h3>Despachado / en ruta <span>${de('DESPACHADO', 'EN_TRANSITO').length}</span></h3>${de('DESPACHADO', 'EN_TRANSITO').map(p => tarjeta(p, p.estado === 'DESPACHADO'
        ? `<button class="btn btn-dark btn-sm mt-2" data-act="transito" data-id="${p.id}">Salida a ruta</button>`
        : `<form data-form="entrega" data-id="${p.id}" class="mt-2" novalidate><div class="input-group input-group-sm"><input class="form-control" name="receptor" placeholder="Recibido por" aria-label="Recibido por"><button class="btn btn-dark">Confirmar</button></div></form>`)).join('')}</div>
      <div class="columna"><h3>Entregados (últimos) <span>${de('ENTREGADO').length}</span></h3>${entregados.map(p => tarjeta(p,
        `<div class="text-secondary mt-1">${fechaHora(p.fechaEntregado)} · ${p.aTiempo ? '<span class="badge text-bg-success">A tiempo</span>' : '<span class="badge text-bg-danger">Con retraso</span>'}</div>`)).join('')}</div></div>`;
  };

  V.dashboard = async () => {
    const I = await api('GET', '/indicadores');
    const total = I.porEstado.reduce((a, e) => a + e.cantidad, 0);
    const COLOR = { REGISTRADO: '#8a8f99', VALIDADO: '#1d4ed8', PREPARACION: '#c98a12', DESPACHADO: '#6d3fc4', EN_TRANSITO: '#6d3fc4', ENTREGADO: '#1f7a4d', ANULADO: '#b4232a' };
    const pct = n => Number(n).toLocaleString('es-PE', { maximumFractionDigits: 2 });
    despues = () => {
      if (grafico) grafico.destroy();
      grafico = new Chart(document.getElementById('grafico-meses'), {
        type: 'bar',
        data: { labels: I.porMes.map(m => new Date(m.mes + '-01T00:00').toLocaleDateString('es-PE', { month: 'short', year: '2-digit' })),
                datasets: [{ label: 'Pedidos', data: I.porMes.map(m => m.pedidos), backgroundColor: '#16181d', borderRadius: 4 }] },
        options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }, animation: false }
      });
    };
    return `<div class="row g-3">
      <div class="col-md-3"><div class="card p-3 kpi r"><small>Índice de cumplimiento de entregas (ICE)</small><b id="kpi-ice">${pct(I.ice)} %</b><small class="text-secondary">Meta: superior a 95 %</small></div></div>
      <div class="col-md-3"><div class="card p-3 kpi a"><small>Nivel de pedidos pendientes (NPP)</small><b id="kpi-npp">${pct(I.npp)} %</b><small class="text-secondary">${I.pendientes} pedidos sin entregar</small></div></div>
      <div class="col-md-3"><div class="card p-3 kpi"><small>Tiempo promedio de atención (TPA)</small><b id="kpi-tpa">${pct(I.tpa)} días</b><small class="text-secondary">Registro → entrega</small></div></div>
      <div class="col-md-3"><div class="card p-3 kpi m"><small>Productos con bajo stock</small><b id="kpi-bajo">${I.stockBajo.length}</b><small class="text-secondary">Disponible ≤ mínimo</small></div></div></div>
    <div class="row g-3 mt-1"><div class="col-lg-7"><div class="card p-3"><h2>Pedidos registrados por mes</h2><canvas id="grafico-meses" height="120"></canvas></div></div>
      <div class="col-lg-5"><div class="card p-3"><h2>Pedidos por estado <small class="text-secondary">${total}</small></h2>${I.porEstado.map(e => `<div class="mb-2">${badge(e.estado)} <b class="float-end">${e.cantidad}</b>
        <div class="barra"><i style="width:${e.cantidad / total * 100}%;background:${COLOR[e.estado]}"></i></div></div>`).join('')}</div></div></div>
    <div class="row g-3 mt-1"><div class="col-lg-6"><div class="card p-3"><h2>Productos con bajo stock</h2>
        ${I.stockBajo.map(b => `<div class="mb-3"><code>${b.codigo}</code> ${esc(b.descripcion)}<span class="text-secondary float-end">${num(b.disponible)} / mín. ${num(b.minimo)}</span>
          <div class="barra"><i style="width:${Math.min(100, b.disponible / Math.max(1, b.minimo) * 100)}%"></i></div></div>`).join('') || '<div class="vacio">Sin alertas</div>'}</div></div>
      <div class="col-lg-6"><div class="card p-3"><h2>Últimos pedidos</h2><table class="table"><tbody>
        ${I.ultimos.map(p => `<tr><td><code>${p.numero}</code></td><td>${esc(p.cliente)}</td><td>${badge(p.estado)}</td><td class="n">${money(p.total)}</td></tr>`).join('')}
      </tbody></table></div></div></div>`;
  };

  /* ---------- render ---------- */
  let despues = null;
  async function render() {
    const mio = ++turno, app = document.getElementById('app');
    window.__ocupado++;
    try {
      if (!sesion) { app.innerHTML = vistaLogin(); flash = null; return; }
      let [mod, sub] = ruta();
      const permitidos = MENU.filter(([k]) => puede(k));
      if (!mod) mod = permitidos[0] ? permitidos[0][0] : 'dashboard';
      despues = null;
      let contenido;
      try {
        contenido = puede(mod) && V[mod] ? await V[mod](sub) : '<div class="card vacio" id="sin-acceso">No tiene permisos para acceder a este módulo.</div>';
      } catch (e) {
        if (e instanceof SesionExpirada) { if (mio === turno) { app.innerHTML = vistaLogin(); flash = null; } return; }
        contenido = `<div class="alert alert-danger">${esc(e.message)}</div>`;
      }
      if (mio !== turno) return; // llegó una navegación más reciente
      app.innerHTML = layout(mod, contenido);
      flash = null;
      if (despues) despues();
    } finally {
      window.__ocupado--;
    }
  }

  async function ejecutar(fn) {
    const antes = location.hash;
    window.__ocupado++;
    try {
      const r = await fn();
      // si la acción cambió de ruta, 'hashchange' dibuja la vista; dibujar aquí también borraría el mensaje
      if (r !== false && location.hash === antes) await render();
    } catch (err) {
      if (err instanceof SesionExpirada) { await render(); return; }
      if (!(err instanceof ErrorNegocio)) { console.error(err); err = new ErrorNegocio('No se pudo conectar con el servidor.'); }
      flash = { tipo: 'danger', msg: err.message };
      await render();
    } finally {
      window.__ocupado--;
    }
  }

  /* ---------- formularios y acciones ---------- */
  const FORM = {
    login: async d => {
      prefill = { form: 'login', data: d };
      sesion = await api('POST', '/auth/login', { correo: d.correo, clave: d.clave });
      guardarSesion(); prefill = {};
      location.hash = '#/';
    },
    usuario: async d => { prefill = { form: 'usuario', data: d }; const u = await api('POST', '/usuarios', d); ok(`Usuario ${u.correo} registrado con rol ${ROL_TXT[u.rol]}.`); },
    cliente: async d => { prefill = { form: 'cliente', data: d }; const c = await api('POST', '/clientes', d); ok(`Cliente ${c.razonSocial} registrado.`); },
    buscarCliente: async d => { filtros.clientes = d.q; },
    buscarProducto: async d => { filtros.inventario = d.q; },
    producto: async d => {
      prefill = { form: 'producto', data: d };
      const p = await api('POST', '/productos', { ...d, precio: entero(d.precio), minimo: entero(d.minimo), stockInicial: entero(d.stockInicial) || 0 });
      ok(`Producto ${p.codigo} registrado.`);
    },
    movimiento: async d => {
      prefill = { form: 'movimiento', data: d };
      const cantidad = entero(d.cantidad);
      validarCantidad(cantidad);
      const p = await api('POST', '/inventario/movimientos', { productoId: Number(d.productoId), tipo: d.tipo, cantidad, referencia: d.referencia });
      ok(`${d.tipo === 'ENTRADA' ? 'Entrada' : 'Salida'} registrada. Stock disponible de ${p.codigo}: ${num(p.disponible)}.`);
    },
    agregarLinea: async d => {
      prefill = { form: 'agregarLinea', data: d };
      const cantidad = entero(d.cantidad);
      validarCantidad(cantidad);
      const ex = borrador.items.find(i => i.productoId === Number(d.productoId));
      if (ex) ex.cantidad += cantidad; else borrador.items.push({ productoId: Number(d.productoId), cantidad });
      prefill = {};
    },
    despacho: async (d, f) => {
      await api('POST', `/distribucion/${f.dataset.id}/despacho`, { transporteId: Number(d.transporteId), guiaRemision: d.guiaRemision });
      ok(`Despacho registrado con guía ${d.guiaRemision.trim()}.`);
    },
    entrega: async (d, f) => { await api('POST', `/distribucion/${f.dataset.id}/entrega`, { receptor: d.receptor }); ok('Entrega confirmada.'); }
  };
  const ACT = {
    verClave: (_, b) => { const i = document.getElementById('clave'); i.type = i.type === 'password' ? 'text' : 'password'; b.textContent = i.type === 'password' ? 'Mostrar' : 'Ocultar'; return false; },
    salir: () => { sesion = null; guardarSesion(); location.hash = ''; },
    reset: async () => { await api('POST', '/admin/restablecer-demo'); ok('Datos de demostración restablecidos.'); },
    estadoUsuario: async d => { const u = await api('PATCH', `/usuarios/${d.id}/estado`, { activo: d.activo === 'true' }); ok(`Usuario ${u.correo} ${u.estado === 'ACTIVO' ? 'activado' : 'desactivado'}.`); },
    filtroPedidos: d => { filtros.pedidos = d.estado; },
    nuevoPedido: () => { borrador = nuevoBorrador(); prefill = {}; location.hash = '#/pedidos/nuevo'; },
    quitarLinea: d => { borrador.items.splice(Number(d.i), 1); },
    editarPedido: async d => {
      const p = await api('GET', '/pedidos/' + d.id);
      borrador = { editId: p.id, numero: p.numero, clienteId: String(p.clienteId), fechaEntrega: p.fechaEntrega,
                   items: p.detalles.map(x => ({ productoId: x.productoId, cantidad: x.cantidad })),
                   propio: Object.fromEntries(p.detalles.map(x => [x.productoId, x.cantidad])) };
      location.hash = '#/pedidos/nuevo';
    },
    guardarPedido: async () => {
      const datos = { clienteId: borrador.clienteId ? Number(borrador.clienteId) : null, fechaEntrega: borrador.fechaEntrega || null, items: borrador.items };
      const p = borrador.editId ? await api('PUT', '/pedidos/' + borrador.editId, datos) : await api('POST', '/pedidos', datos);
      ok(`Pedido ${p.numero} ${borrador.editId ? 'actualizado' : 'registrado'}. Stock reservado para ${p.detalles.length} producto(s).`);
      borrador = nuevoBorrador();
      location.hash = `#/pedidos/${p.id}`;
    },
    estadoPedido: async d => { const p = await api('POST', `/pedidos/${d.id}/estado`, { estado: d.estado }); ok(`Pedido ${p.numero} → ${ESTADO[p.estado]}.`); },
    transito: async d => { await api('POST', `/distribucion/${d.id}/transito`); ok('Pedido en ruta.'); }
  };

  document.addEventListener('submit', e => {
    const f = e.target, fn = FORM[f.dataset.form];
    if (!fn) return;
    e.preventDefault();
    ejecutar(() => fn(Object.fromEntries(new FormData(f)), f));
  });
  document.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b || b.disabled) return;
    e.preventDefault();
    ejecutar(() => ACT[b.dataset.act](b.dataset, b));
  });
  document.addEventListener('change', e => {
    const el = e.target;
    if (el.dataset.change === 'borrador') { borrador[el.name] = el.value; ejecutar(() => {}); }
    if (el.dataset.change === 'rol') ejecutar(async () => { const u = await api('PATCH', `/usuarios/${el.dataset.id}/rol`, { rol: el.value }); ok(`Rol de ${u.correo} actualizado a ${ROL_TXT[u.rol]}.`); });
  });
  window.addEventListener('hashchange', render);
  render();
})();
