# Сборка в IntelliJ IDEA

1. Нужен **JDK 17** (File → Project Structure → SDKs → Add SDK → Download JDK → версия 17, например Temurin).
2. **File → Open** → выбери папку `esper` (где лежит build.gradle) → "Trust Project".
3. **File → Settings → Build, Execution, Deployment → Build Tools → Gradle**:
   - *Use Gradle from*: **'gradle-wrapper.properties' file**
   - *Gradle JVM*: **17**
4. Подожди синхронизацию Gradle (первый раз 5–10 минут: качает Minecraft и Fabric).
5. Справа вкладка **Gradle → Tasks → build → build**.
6. Готовый мод: `build/libs/esper-breakpoint-1.0.0.jar` → в `.minecraft/mods`.

Запуск игры прямо из IDE для теста: Gradle → Tasks → fabric → **runClient**.
