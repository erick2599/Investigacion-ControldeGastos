# Recursos para la ficha de Play Store

Esta carpeta contiene los recursos gráficos de la ficha de ControlDeGastos.

## Archivos

| Archivo | Uso | Especificación |
| --- | --- | --- |
| `icono-play-512.png` | Icono de la app en Play Store | 512×512 px, PNG, 32 bits, menos de 1 MB |
| `grafico-destacado-1024x500.png` | Gráfico destacado de la ficha | 1024×500 px, PNG sin transparencia |
| `generate-assets.ps1` | Script que regenera ambos recursos | PowerShell + System.Drawing (Windows) |

## Regenerar

Desde la raíz del proyecto:

```powershell
powershell -ExecutionPolicy Bypass -File store-assets/generate-assets.ps1
```

El script usa la misma paleta verde de la app (`#2E7D32`, `#1B5E20`) y el
icono de cartera del lanzador. Si cambia la identidad visual, actualizar los
colores y las formas del script.

## Capturas de pantalla

Play Console pide como mínimo **2 capturas** y permite hasta **8** por tipo de
dispositivo. Las capturas deben ser de la app real, no maquetas.

### Especificaciones

- Formato PNG o JPEG, sin transparencia.
- Lado menor: 320 px como mínimo; lado mayor: 3840 px como máximo.
- Proporción entre 16:9 y 9:16.
- Sin marcos de dispositivo obligatorios; se recomienda mostrar la pantalla limpia.
- Sin datos personales reales, notificaciones del sistema ni texto engañoso.

### Capturas sugeridas

1. **Inicio:** «Disponible este mes», «Balance histórico» y movimientos.
2. **Movimientos fijos:** insignias «Fijo», «Variable» y «Recurrente».
3. **Presupuesto:** uso, adherencia y aviso al 80 % o 100 %.
4. **Informes:** gráficas por categoría y balance.
5. **Nuevo gasto:** formulario con recibo adjunto.
6. **Cuenta:** menú con «Política de privacidad» y «Eliminar cuenta».

Usar una cuenta de demostración con montos y conceptos ficticios. Evitar
nombres de personas reales, correos personales y fotografías de recibos reales.

### Tablets

La app se probó en tablet. Se recomienda subir capturas de tablet de 7" y 10"
si se quiere mostrar la ficha en esos formatos. Play Console permite secciones
separadas para teléfono, tablet de 7" y tablet de 10".

## Textos

Los textos completos de la ficha y las respuestas de Seguridad de los datos
están en `Docs/PLAY-STORE-FICHA-Y-DATA-SAFETY.md`.
