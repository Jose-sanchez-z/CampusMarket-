"""S4-T07. Ejecutar únicamente contra el stack local con semillas de demostración."""
import os
from pathlib import Path
from uuid import uuid4

from playwright.sync_api import expect, sync_playwright

WEB = os.getenv("WEB_URL", "http://localhost:5173")
API = os.getenv("API_URL", "http://localhost:8080")
OUT = Path(__file__).resolve().parent
FOTO = OUT.parents[2] / "frontend/src/assets/img/logo-claro.png"


def captura(page, nombre):
    page.screenshot(path=OUT / (nombre + ".png"), full_page=True)


def login(browser, cuenta, clave="Campus123*"):
    page = browser.new_page()
    page.goto(WEB + "/login")
    page.locator("input[type=email]").fill(cuenta + "@gmail.com")
    page.locator("input[type=password]").fill(clave)
    page.locator("button[type=submit]").click()
    page.wait_for_url("**/catalogo*")
    return page


def comprobar(response, status):
    assert response.status == status, (response.url, response.status, response.text())
    return response.json()


def enviar_ui(page, boton, metodo, ruta, status):
    with page.expect_response(lambda r: r.url == API + ruta and r.request.method == metodo) as pending:
        page.get_by_role("button", name=boton, exact=True).click()
    return comprobar(pending.value, status)


def publicar(page, titulo):
    page.goto(WEB + "/productos/nuevo")
    page.locator("#titulo").fill(titulo)
    page.locator("#descripcion").fill("Producto de demostración para el recorrido de compraventa.")
    page.locator("#categoria").select_option(label="Electrónica")
    page.locator("#precio").fill("50000")
    page.locator("#imagen").set_input_files(FOTO)
    producto = enviar_ui(page, "Publicar producto", "POST", "/productos", 201)
    page.wait_for_url("**/catalogo*")
    return producto["id"]


def ejecutar(browser):
    vendedor = login(browser, "activa1")
    comprador = login(browser, "activa2")
    tercero = login(browser, "interesado3")
    titulo = "Calculadora QA " + uuid4().hex[:8]
    pid = publicar(vendedor, titulo)
    ruta = f"/productos/{pid}"
    tarjeta = vendedor.get_by_text(titulo, exact=True)
    expect(tarjeta).to_be_visible()
    captura(vendedor, "CP-07")
    vendedor.goto(WEB + ruta + "/editar")
    vendedor.locator("#descripcion").fill("Calculadora revisada para la venta de demostración.")
    enviar_ui(vendedor, "Guardar cambios", "PUT", ruta, 200)
    vendedor.goto(WEB + ruta + "/editar")
    expect(vendedor.locator("#descripcion")).to_have_value("Calculadora revisada para la venta de demostración.")
    captura(vendedor, "CP-08")
    vendedor.goto(WEB + f"/panel-vendedor/{pid}")
    vendedor.get_by_placeholder("20").fill("20")
    enviar_ui(vendedor, "Guardar descuento", "PUT", ruta + "/descuento", 200)
    comprador.goto(WEB + "/catalogo?busqueda=" + titulo)
    comprador.get_by_text(titulo, exact=True).click()
    comprador.wait_for_url(WEB + ruta)
    expect(comprador.get_by_text("$40.000 COP", exact=True)).to_be_visible()
    expect(comprador.locator('a[href*="wa.me/573001112233"]').first).to_be_visible()
    enviar_ui(comprador, "Estoy interesado", "POST", ruta + "/intereses", 201)
    expect(comprador.get_by_role("button", name="Ya mostraste interés")).to_be_disabled()
    captura(comprador, "CP-12")
    vendedor.goto(WEB + ruta)
    expect(vendedor.get_by_text("Luis Activo Dos", exact=True)).to_be_visible()
    vendedor.get_by_role("button", name="Marcar como vendido").click()
    venta = enviar_ui(vendedor, "Confirmar venta", "POST", ruta + "/venta", 201)
    expect(vendedor.get_by_text("Producto vendido", exact=True).first).to_be_visible()
    captura(vendedor, "CP-13")
    comprador.goto(WEB + "/catalogo")
    comprador.get_by_role("link", name="Mi Perfil").click()
    compra = comprador.locator(".historial li").filter(has_text=titulo)
    expect(compra).to_contain_text("$40.000 COP")
    expect(compra).to_contain_text("Ana Activa Uno")
    compra.get_by_role("link", name="Calificar vendedor").click()
    comprador.wait_for_url(WEB + ruta + "#calificar")
    expect(comprador.locator("#calificar")).to_be_focused()
    comprador.locator('label[for="cal-estrella-5"]').click()
    comprador.locator("textarea").fill("Entrega puntual y producto en buen estado.")
    calificacion = f"/ventas/{venta['ventaId']}/calificacion"
    respuesta = enviar_ui(comprador, "Enviar calificación", "POST", calificacion, 201)
    assert respuesta["estrellas"] == 5
    expect(comprador.get_by_text("Gracias por tu calificación")).to_be_visible()
    captura(comprador, "CP-14")
    comprador.goto(WEB + "/perfil")
    expect(compra.get_by_role("img", name="5 de 5 estrellas")).to_be_visible()
    compra.get_by_role("link", name=titulo).click()
    expect(comprador.get_by_text("Ya calificaste esta compra")).to_be_visible()
    expect(comprador.locator("#cal-estrella-5")).to_have_count(0)
    print("Compraventa OK", pid, venta["ventaId"], flush=True)

    segundo = publicar(vendedor, titulo + " moderación")
    estado = f"/admin/productos/{segundo}/estado"
    motivo = {"estado": "INACTIVO", "motivo": "Prueba de moderación"}
    comprobar(vendedor.request.post(API + ruta + "/venta", data={"compradorId": venta["compradorId"]}), 409)
    comprobar(tercero.request.post(API + calificacion, data={"estrellas": 5, "comentario": "Prueba"}), 403)
    comprobar(tercero.request.patch(API + estado, data=motivo), 403)
    print("Negativos OK: 409, 403, 403", flush=True)

    admin = login(browser, "admin", "Admin123*")
    admin.goto(WEB + "/admin/productos")
    admin.wait_for_load_state("networkidle")
    falta_panel = admin.url.rstrip("/") != WEB + "/admin/productos"
    if falta_panel:
        captura(admin, "defecto-panel-admin")
    lista = comprobar(admin.request.get(API + "/admin/productos", params={"busqueda": titulo + " moderación"}), 200)
    assert any(p["id"] == segundo for p in lista["contenido"])
    if falta_panel:
        cambio = comprobar(admin.request.patch(API + estado, data=motivo), 200)
    else:
        fila = admin.get_by_role("row").filter(has_text=titulo + " moderación")
        with admin.expect_response(lambda r: r.url == API + estado and r.request.method == "PATCH") as pending:
            fila.get_by_role("button", name="Desactivar").click()
            dialogo = admin.get_by_role("dialog")
            if dialogo.is_visible():
                campo = dialogo.get_by_role("textbox")
                if campo.count():
                    campo.fill(motivo["motivo"])
                dialogo.get_by_role("button", name="Confirmar").click()
        cambio = comprobar(pending.value, 200)
    assert cambio["moderado"] and cambio["estado"] == "INACTIVO"
    comprador.goto(WEB + "/catalogo?busqueda=" + titulo + " moderación")
    expect(comprador.get_by_role("heading", name="No encontramos productos", exact=False).first).to_be_visible()
    visitante = browser.new_context()
    comprobar(visitante.request.get(API + f"/productos/{segundo}"), 404)
    error = comprobar(vendedor.request.patch(API + f"/productos/{segundo}/estado", data={"estado": "DISPONIBLE"}), 409)
    assert error["codigo"] == "PRODUCTO_MODERADO"
    print("Moderación API OK", segundo, "ruta final:", admin.url, flush=True)
    assert not falta_panel, "Falta la vista /admin/productos; moderación comprobada por API."


if __name__ == "__main__":
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv("CHROMIUM"))
        try:
            ejecutar(browser)
        finally:
            browser.close()
