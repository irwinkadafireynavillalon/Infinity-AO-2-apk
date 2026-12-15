# Infinity AO 2 APK

Aplicación Android nativa Kotlin/Jetpack Compose del ecosistema Infinity AO. La estructura del proyecto incluye orquestación central, contratos y coordinación de módulos, regulador/refutador, registro RMEE, políticas de seguridad, almacenamiento por niveles, actualización, IA híbrida, RAG offline, navegador, archivos, medios, terminal, herramientas, permisos y servicios de inicio/segundo plano.

## Requisitos
- Android Studio y JDK 17.
- Android SDK Platform 36 y Build Tools 36.
- Gradle según `gradle/wrapper/gradle-wrapper.properties`.
- Internet para descargar dependencias; algunas funciones requieren proveedores/endpoints configurados.

## Compilación
```bash
chmod +x gradlew
./gradlew --version
./gradlew clean assembleDebug
./gradlew test
./gradlew lint
``
APK Debug: `app/build/outputs/apk/debug/app-debug.apk`.

## Configuración
Usa `.env.example` como referencia y crea archivos locales ignorados por Git. Los secretos deben residir en GitHub Actions Secrets o un gestor seguro. Nunca publiques tokens, credenciales, claves privadas ni keystores.

## Validación integral
Ejecuta pruebas unitarias e instrumentales; revisa las pruebas específicas de Infinity AO en `app/src/test`. Verifica en dispositivo real los permisos, arranque, notificaciones, foreground service, almacenamiento, terminal, integraciones MCP/IA y actualizaciones. Los servicios externos requieren configuración independiente.

## Firma y actualización
Configura el keystore de Release mediante variables seguras. No cambies el applicationId ni el certificado de firma de una instalación ya distribuida sin un plan de migración compatible.
