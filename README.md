# Sandevistan Trails (Fabric, Minecraft 26.3)

Клиентский мод: убирает стандартные частицы-пузырьки эффекта Скорости у игроков и оставляет за ними полупрозрачные разноцветные силуэты в стиле Сандевистана из *Cyberpunk: Edgerunners*.

## Сборка
1. Распакуйте архив в папку без кириллицы в пути.
2. Установите JDK 25 и Gradle 9.6.0.
3. Выполните `gradle build` (или создайте обёртку командой `gradle wrapper --gradle-version 9.6.0`, затем `./gradlew build`).
4. Скопируйте `.jar` из `build/libs/` в `.minecraft/mods`.
