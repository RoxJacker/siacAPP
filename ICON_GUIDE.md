# 🎨 Icono de App SIAC - Guía de Personalización

## ✅ Icono Nuevo Instalado

He reemplazado el icono verde de Android por un **diseño personalizado** para tu app de salud cardíaca:

- 🔴 **Fondo**: Gradiente rojo (simboliza salud cardíaca)
- ❤️ **Primer plano**: Corazón blanco con línea de electrocardiograma (ECG)
- 🎯 **Diseño**: Profesional y relacionado con tu app

## 📱 Cómo Ver el Nuevo Icono

1. **Sincroniza el proyecto**: `Build → Make Project` o `Ctrl+F9`
2. **Desinstala la app anterior** (si está instalada)
3. **Instala de nuevo**: `Run → Run 'app'`

El nuevo icono aparecerá en el launcher de Android.

## 🎨 Personalizar Colores

### Cambiar el color del fondo

Edita `ic_launcher_background.xml` y modifica estos colores:

```xml
<gradient
    android:angle="135"
    android:startColor="#EF5350"  <!-- Color inicio (rojo claro) -->
    android:endColor="#E53935"     <!-- Color final (rojo oscuro) -->
    android:type="linear" />
```

**Paletas sugeridas**:
- **Azul médico**: `startColor="#42A5F5"` `endColor="#1E88E5"`
- **Verde salud**: `startColor="#66BB6A"` `endColor="#43A047"`
- **Púrpura premium**: `startColor="#AB47BC"` `endColor="#8E24AA"`
- **Naranja energía**: `startColor="#FF7043"` `endColor="#F4511E"`

### Cambiar el color del icono

Edita `ic_launcher_foreground.xml` y modifica `android:fillColor` y `android:strokeColor`:

```xml
<!-- Para corazón de otro color -->
<path
    android:fillColor="#FFFFFF"  <!-- Color del corazón -->
    android:strokeColor="#FFFFFF"  <!-- Color del borde -->
    .../>
```

## 🖼️ Generar Iconos Profesionales (Recomendado)

Para un icono más profesional, usa herramientas online:

### Opción 1: Android Studio (Más fácil)
1. Click derecho en carpeta `res/`
2. `New → Image Asset`
3. Sube tu imagen (PNG 512x512px)
4. Ajusta padding y formas
5. `Next → Finish`

### Opción 2: Herramientas Online
- **Icon Kitchen**: https://icon.kitchen/
- **App Icon Generator**: https://www.appicon.co/
- **Figma**: https://www.figma.com (para diseño personalizado)

### Opción 3: IA Generativa
Usa herramientas como:
- DALL-E: https://openai.com/dall-e
- Midjourney
- Adobe Firefly

Prompt sugerido:
```
"App icon for heart rate monitoring app, 
modern minimalist design, red and white colors, 
heart symbol with ECG line, flat design, 
professional medical style"
```

## 📁 Archivos del Icono

El icono de Android se compone de:

```
app/src/main/res/
├── mipmap-mdpi/       (48x48px)
├── mipmap-hdpi/       (72x72px)
├── mipmap-xhdpi/      (96x96px)
├── mipmap-xxhdpi/     (144x144px)
├── mipmap-xxxhdpi/    (192x192px)
└── drawable/
    ├── ic_launcher_background.xml  ← Fondo (gradiente rojo)
    └── ic_launcher_foreground.xml  ← Icono (corazón + ECG)
```

## 🔄 Tipos de Iconos

### Adaptive Icon (Actual)
- Se adapta a diferentes formas (círculo, cuadrado, squircle)
- Tiene fondo y primer plano separados
- Permite efectos de parallax

### Legacy Icon (Opcional)
Si quieres un icono fijo para todas las formas:
1. Crea imagen PNG 512x512px
2. Usa Android Studio Image Asset
3. Selecciona "Launcher Icons (Legacy)"

## 🎯 Mejores Prácticas

### ✅ Hacer:
- Diseño simple y reconocible
- Colores que contrasten bien
- Relacionado con la función de la app
- Probar en diferentes fondos de pantalla

### ❌ Evitar:
- Demasiados detalles (se ven mal en pequeño)
- Texto en el icono
- Colores muy similares entre fondo y primer plano
- Iconos muy complejos

## 🖌️ Recursos de Diseño

### Iconos Gratis
- **Material Icons**: https://fonts.google.com/icons
- **Heroicons**: https://heroicons.com/
- **Feather Icons**: https://feathericons.com/

### Colores de Salud/Médicos
```
Rojo cardíaco: #E53935, #EF5350, #F44336
Azul médico:   #1976D2, #2196F3, #42A5F5
Verde vital:   #388E3C, #4CAF50, #66BB6A
Morado tech:   #7B1FA2, #9C27B0, #AB47BC
```

## 🔧 Solución de Problemas

### El icono no cambia
1. Desinstala completamente la app del dispositivo
2. `Build → Clean Project`
3. `Build → Rebuild Project`
4. Reinstala la app

### El icono se ve borroso
- Asegúrate de tener todas las resoluciones (mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi)
- Usa Image Asset de Android Studio para generar todas las versiones

### El icono tiene bordes extraños
- Revisa que el fondo sea opaco (sin transparencia)
- El primer plano puede tener transparencia

## 📖 Referencias

- [Android Icon Design Guidelines](https://developer.android.com/guide/practices/ui_guidelines/icon_design_adaptive)
- [Material Design Icons](https://m3.material.io/styles/icons/overview)
- [Adaptive Icons Documentation](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive)

---

Si necesitas ayuda para crear un icono más personalizado o quieres que te ayude a implementar un diseño específico, ¡dímelo! 🎨
