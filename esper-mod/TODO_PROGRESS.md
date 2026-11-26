# ESPER: BREAKPOINT — прогресс переработки

## Окружение
- Java 17: установлен (apt openjdk-17-jdk-headless)
- Gradle: /opt/gradle/gradle-8.8/bin/gradle (не через wrapper)
- Сборка: `cd /home/project/esper-mod/esper && /opt/gradle/gradle-8.8/bin/gradle build -x test --no-daemon` — БАЗОВАЯ СБОРКА УСПЕШНА (jar в build/libs)

## Сделано
1. PsyBreak.java — система разрушения: shatter (сфера), shatterWithCracks, beam (конус), levitate (телекинез блоков). Защита: unbreakable-список (бедрок, обсидиан, порталы и т.д.), дроп по шансу.
2. EsperConfig.java — accumulationMultiplier 0.35→1.1; новые поля: blockDamage, maxBreakRadius(8), blockDropChance(0.35), maxLevitatedBlocks(24).
3. EsperMod.java — gain: быстрее накопление (fatigue*1.1, percent*0.8); triggerExplosion: + PsyBreak.shatter; startTransition: растянут до 130 тиков (кинематографичная ???), levitate+shatter; startOverload: кратер 4.5; TRANSITION tick: звуки на 40/70/95/105, вторая волна левитации, кольца.
4. EmotionAbilities.java — ANGER: tier1/2/3 разрушение (кратер 5.5 через shatterWithCracks); SADNESS ult: 8 эрозий вокруг; добавлен import BlockPos.
5. TODO-файл (этот).

## Осталось (приоритет)
1. EsperAbilities.java: добавить PsyBreak в eruption/impulseChain/devastatingWaves/totalRelease (кратеры/борозды) — быстро.
2. Компиляция после правок.
3. Духи-сущности (п.5 ТЗ): 3-4 моба (SpiritEntity — летающий нейтральный, VengefulSpirit — агрессивный снарядами, WraithKing — редкий босс). Модели кодом (ModelPart), текстуры python-PNG, регистрация FabricDefaultAttributeRegistry + спавн, entity JSON (spawn densities в fabric.mod.json не нужны — использовать Fabric BiomeModification или MixingSpawns). Проще: зарегистрировать спавны через BiomeModifications в коде.
4. Новый акцессуар: перерисовать implant.png/implant_glow.png (python, 64x64, органика — ядро/нервные волокна), обновить ImplantModel (органические части вместо "c0..c12" киберкубов).
5. Аура: EsperClient.aura — плавная по проценту (частицы чаще при высоком pct, разные на 25/50/75/100) — лёгкая правка.
6. HUD: EsperHud — скруглить, анимация заполнения уже есть (shown); добавить пульс на порогах — лёгкая правка.
7. Финальная сборка + фикс ошибок.

## Заметки
- Не переписывать EsperFx/ScreenFx/PsychicWorldFx — работают.
- Спавн духов: BiomeModifications.addSpawn(ModificationPhase.ADDITIONS, SELECT_ALL_BIOMES, SpawnType...).
- Сущности: class extends HostileEntity / FlyingEntity, регистрация EntityType в EsperMod.onInitialize.
