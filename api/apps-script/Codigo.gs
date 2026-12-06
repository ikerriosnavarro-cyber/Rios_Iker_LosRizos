/**
 * Relé de correo de Los Rizos Fit Hub (Google Apps Script).
 *
 * Render, en el plan gratis, no deja usar Gmail por SMTP (tiene cerrados los puertos 25, 465 y 587).
 * Por eso la API manda los correos aquí por HTTPS y este script los envía con mi cuenta de Gmail.
 *
 * La API hace un POST con este JSON:
 *   { "secret": "...", "to": "cliente@correo.com", "subject": "Asunto", "html": "<html>...</html>" }
 * y el script contesta:
 *   { "ok": true }  o  { "ok": false, "error": "..." }
 *
 * Cómo publicarlo (está explicado paso a paso en docs/api.md):
 *   1. script.google.com > Nuevo proyecto > pegar este código.
 *   2. Configuración del proyecto > Propiedades del script > añadir SECRET con la clave de SECRETO_LEEME.txt.
 *   3. Implementar > Nueva implementación > Aplicación web. Ejecutar como: yo. Acceso: cualquier usuario.
 *   4. Copiar la URL (acaba en /exec) y ponerla en Render como MAIL_RELAY_URL.
 *
 * @author Iker Ríos Navarro
 */

/** Nombre que ve el cliente como remitente. */
var REMITENTE = 'Los Rizos Fit Hub';

/**
 * Recibe la petición de la API y envía el correo.
 * @param {Object} e la petición (e.postData.contents es el JSON)
 * @return {TextOutput} JSON con ok o error
 */
function doPost(e) {
  try {
    var datos = JSON.parse(e.postData.contents);
    var secreto = PropertiesService.getScriptProperties().getProperty('SECRET');
    if (!secreto || datos.secret !== secreto) {
      return responder({ ok: false, error: 'Clave incorrecta' });
    }
    if (!datos.to || !datos.subject || !datos.html) {
      return responder({ ok: false, error: 'Faltan datos (to, subject o html)' });
    }
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(datos.to)) {
      return responder({ ok: false, error: 'Correo no válido' });
    }
    MailApp.sendEmail({
      to: datos.to,
      subject: datos.subject,
      htmlBody: datos.html,
      name: REMITENTE
    });
    return responder({ ok: true, quedan: MailApp.getRemainingDailyQuota() });
  } catch (error) {
    return responder({ ok: false, error: String(error) });
  }
}

/**
 * Para comprobar en el navegador que la URL funciona (no envía nada).
 * @return {TextOutput} JSON
 */
function doGet() {
  return responder({ ok: true, servicio: 'Relé de correo de Los Rizos' });
}

/**
 * Prueba desde el editor (botón Ejecutar): se manda un correo a ti mismo.
 * La primera vez Google pide permiso para enviar correos en tu nombre.
 */
function probar() {
  MailApp.sendEmail({
    to: Session.getActiveUser().getEmail(),
    subject: 'Prueba del relé de Los Rizos',
    htmlBody: '<p>Si te llega este correo, el relé funciona.</p>',
    name: REMITENTE
  });
}

function responder(objeto) {
  return ContentService.createTextOutput(JSON.stringify(objeto)).setMimeType(ContentService.MimeType.JSON);
}
