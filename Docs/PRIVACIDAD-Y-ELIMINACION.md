# Privacidad y eliminación de cuenta

Sitio público de ControlDeGastos publicado con Firebase Hosting.

## URLs

| Página | URL |
| --- | --- |
| Portada legal | https://controldegastosapp-3d716.web.app |
| Política de privacidad | https://controldegastosapp-3d716.web.app/privacidad |
| Eliminación de cuenta | https://controldegastosapp-3d716.web.app/eliminar-cuenta |

Estas URLs se usan en Play Console:

- **Política de privacidad** (ficha de Play Store): `/privacidad`
- **Eliminación de cuenta** (Data Safety): `/eliminar-cuenta`

La app también abre la política desde **Cuenta → Política de privacidad**.

## Archivos

- `public/index.html`: portada con enlaces.
- `public/privacidad.html`: política de privacidad.
- `public/eliminar-cuenta.html`: instrucciones de eliminación y datos borrados.
- `public/styles.css`: estilos compartidos.
- `public/404.html`, `public/favicon.svg`, `public/robots.txt`, `public/sitemap.xml`.
- `firebase.json`: configuración de Hosting (`cleanUrls`, cabeceras de seguridad).

## Publicar cambios

Desde la raíz del proyecto:

```powershell
firebase deploy --only hosting --project controldegastosapp-3d716
```

## Datos de contacto publicados

- Correo: `erick2599@gmail.com`
- Desarrollador: Erick Vlasdimir Gaitán Ramírez

## Pendiente al cambiar la app

Si cambian los datos recopilados, los servicios usados o el procedimiento de
eliminación, actualiza las páginas y la fecha de «Última actualización». La
política debe coincidir con la sección **Seguridad de los datos** de Play
Console.
