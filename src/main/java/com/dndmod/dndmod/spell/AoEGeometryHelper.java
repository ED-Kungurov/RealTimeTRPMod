package com.dndmod.dndmod.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.*;

/**
 * Утилитный класс для расчёта областей эффекта (AoE) заклинаний
 * в кубическом мире Minecraft.
 *
 * Все формы рассчитываются с учётом преград (стен, полов):
 * используется BFS (обход в ширину) от точки начала, который
 * распространяется только через проходимые блоки. Это означает,
 * что заклинание НЕ может пройти сквозь стену, даже если
 * геометрически точка попадает в область.
 *
 * Поддерживаемые формы:
 * 1. Сфера  — распространяется от центра во все стороны на заданный радиус
 * 2. Линия  — луч заданной длины, ширины и высоты вдоль направления
 * 3. Куб    — куб с центром в заданной точке, задаётся расстоянием от центра до грани
 * 4. Цилиндр — столб с круглым основанием, задаётся радиусом и высотой
 * 5. Конус  — конус, расширяющийся от точки в заданном направлении
 *
 * Все размеры указываются в блоках (1 блок ≈ 5 футов D&D).
 */
public class AoEGeometryHelper {

    public static boolean DEBUG_PLACE_GLASS = false;

    private static void placeDebugGlass(Level level, Set<BlockPos> blocks) {
        if (!DEBUG_PLACE_GLASS || level == null || level.isClientSide() || blocks == null || blocks.isEmpty()) {
            return;
        }
        BlockState glass = net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState();
        for (BlockPos pos : blocks) {
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, glass, 3);
            }
        }
    }

    /**
     * Единый диспетчер расчёта области эффекта по {@link Spell.AoEShape} через BFS.
     */
    public static Set<BlockPos> calculateArea(Level level, Spell.AoEShape shape, Vec3 origin, Vec3 direction,
                                              double sizeBlocks, double widthBlocks, double heightBlocks,
                                              double halfAngleDeg, boolean debugVisualize) {
        if (level == null || shape == null || shape == Spell.AoEShape.NONE || origin == null || sizeBlocks <= 0.0) {
            return Set.of();
        }
        Vec3 safeDir = (direction != null && direction.lengthSqr() > 1e-6) ? direction : new Vec3(0, 0, 1);
        return switch (shape) {
            case SPHERE -> calculateSphere(level, origin, sizeBlocks, debugVisualize);
            case CONE -> calculateCone(level, origin, safeDir, sizeBlocks, halfAngleDeg > 0.0 ? halfAngleDeg : 30.0, debugVisualize);
            case LINE -> calculateLine(level, origin, safeDir, sizeBlocks,
                    widthBlocks > 0.0 ? widthBlocks : 2.0,
                    heightBlocks > 0.0 ? heightBlocks : 2.0, debugVisualize);
            case CYLINDER -> calculateCylinder(level, origin, sizeBlocks,
                    heightBlocks > 0.0 ? heightBlocks : 5.0, debugVisualize);
            case CUBE -> calculateCube(level, origin, Math.max(0.5, sizeBlocks / 2.0), debugVisualize);
            default -> Set.of();
        };
    }

    /**
     * Разбивает область AoE (с учётом стен через BFS) на упорядоченные оболочки-слои
     * от центра/источника (индекс 0) к внешней границе (индекс size - 1).
     */
    public static List<Set<BlockPos>> calculateAreaLayers(Level level, Spell.AoEShape shape, Vec3 origin, Vec3 direction,
                                                          double sizeBlocks, double widthBlocks, double heightBlocks,
                                                          double halfAngleDeg) {
        Set<BlockPos> all = calculateArea(level, shape, origin, direction,
                sizeBlocks, widthBlocks, heightBlocks, halfAngleDeg, false);
        if (all.isEmpty()) {
            return List.of();
        }
        TreeMap<Integer, Set<BlockPos>> buckets = new TreeMap<>();
        for (BlockPos pos : all) {
            double dx = pos.getX() + 0.5 - origin.x;
            double dy = pos.getY() + 0.5 - origin.y;
            double dz = pos.getZ() + 0.5 - origin.z;
            int shell = switch (shape) {
                case CYLINDER -> (int) Math.round(Math.hypot(dx, dz));
                case CUBE -> (int) Math.round(Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))));
                default -> (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
            };
            buckets.computeIfAbsent(Math.max(0, shell), k -> new LinkedHashSet<>()).add(pos);
        }
        return new ArrayList<>(buckets.values());
    }

    /**
     * Чисто математический расчёт слоёв для 3D-превью в редакторе эффектов (без Level).
     * Использует ту же геометрию и группировку слоёв, что и {@link #calculateAreaLayers},
     * с ограничением радиуса до 7 блоков для стабильного FPS в интерфейсе.
     */
    public static List<Set<BlockPos>> calculatePreviewLayers(Spell.AoEShape shape,
                                                             double sizeBlocks, double widthBlocks,
                                                             double heightBlocks, double halfAngleDeg) {
        if (shape == null || shape == Spell.AoEShape.NONE) {
            return List.of();
        }
        double clampedSize = Math.max(1.0, Math.min(7.0, sizeBlocks));
        double clampedW = Math.max(1.0, Math.min(7.0, widthBlocks > 0.0 ? widthBlocks : 2.0));
        double clampedH = Math.max(1.0, Math.min(7.0, heightBlocks > 0.0 ? heightBlocks : 5.0));
        double angleRad = Math.toRadians(Math.max(5.0, Math.min(80.0, halfAngleDeg > 0.0 ? halfAngleDeg : 30.0)));
        double cosAngle = Math.cos(angleRad);

        TreeMap<Integer, Set<BlockPos>> buckets = new TreeMap<>();
        int r = (int) Math.ceil(clampedSize);
        switch (shape) {
            case SPHERE -> {
                double rSq = clampedSize * clampedSize;
                for (int x = -r; x <= r; x++) {
                    for (int y = -r; y <= r; y++) {
                        for (int z = -r; z <= r; z++) {
                            double dSq = x * x + y * y + z * z;
                            if (dSq <= rSq + 0.01) {
                                int shell = (int) Math.round(Math.sqrt(dSq));
                                buckets.computeIfAbsent(shell, k -> new LinkedHashSet<>()).add(new BlockPos(x, y, z));
                            }
                        }
                    }
                }
            }
            case CUBE -> {
                int half = Math.max(1, (int) Math.round(clampedSize * 0.5));
                for (int x = -half; x <= half; x++) {
                    for (int y = -half; y <= half; y++) {
                        for (int z = -half; z <= half; z++) {
                            int shell = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
                            buckets.computeIfAbsent(shell, k -> new LinkedHashSet<>()).add(new BlockPos(x, y, z));
                        }
                    }
                }
            }
            case CYLINDER -> {
                double rSq = clampedSize * clampedSize;
                int h = (int) Math.ceil(clampedH);
                int hMin = -(h / 2);
                int hMax = hMin + h - 1;
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        double dSq = x * x + z * z;
                        if (dSq <= rSq + 0.01) {
                            int shell = (int) Math.round(Math.sqrt(dSq));
                            for (int y = hMin; y <= hMax; y++) {
                                buckets.computeIfAbsent(shell, k -> new LinkedHashSet<>()).add(new BlockPos(x, y, z));
                            }
                        }
                    }
                }
            }
            case CONE -> {
                double maxLenSq = clampedSize * clampedSize;
                int maxLat = (int) Math.ceil(clampedSize * Math.sin(angleRad)) + 1;
                for (int z = 0; z <= r; z++) {
                    for (int x = -maxLat; x <= maxLat; x++) {
                        for (int y = -maxLat; y <= maxLat; y++) {
                            double len = Math.sqrt(x * x + y * y + z * z);
                            if (len * len > maxLenSq + 0.01) continue;
                            if (len < 0.01 || (z / len) >= cosAngle) {
                                int shell = (int) Math.round(len);
                                buckets.computeIfAbsent(shell, k -> new LinkedHashSet<>()).add(new BlockPos(x, y, z - r / 2));
                            }
                        }
                    }
                }
            }
            case LINE -> {
                int halfW = Math.max(0, (int) Math.floor(clampedW * 0.5));
                int h = Math.max(1, (int) Math.round(clampedH * 0.5));
                for (int z = 0; z <= r; z++) {
                    for (int x = -halfW; x <= halfW; x++) {
                        for (int y = 0; y < h; y++) {
                            buckets.computeIfAbsent(z, k -> new LinkedHashSet<>()).add(new BlockPos(x, y, z - r / 2));
                        }
                    }
                }
            }
            default -> {
                return List.of();
            }
        }
        return new ArrayList<>(buckets.values());
    }

    // ==========================================
    //       ОБЩИЕ УТИЛИТНЫЕ МЕТОДЫ
    // ==========================================

    /**
     * Проверяет, задета ли сущность областью эффекта.
     *
     * Логика: берём AABB (хитбокс) сущности, определяем все блоки,
     * которые этот хитбокс пересекает, и проверяем — есть ли хоть один
     * из этих блоков в наборе задетых блоков (affectedBlocks).
     *
     * Пример: скелет высотой 2 блока стоит на блоке (10, 64, 20).
     * Его хитбокс пересекает блоки (10,64,20) и (10,65,20).
     * Если хоть один из них есть в affectedBlocks — скелет задет.
     *
     * @param entity         Сущность для проверки
     * @param affectedBlocks Набор блоков, задетых областью эффекта
     * @return true если сущность задета
     */
    public static boolean isEntityAffected(LivingEntity entity, Set<BlockPos> affectedBlocks) {
        AABB box = entity.getBoundingBox();

        // Находим диапазон блоков, которые пересекает хитбокс сущности
        int minX = (int) Math.floor(box.minX);
        int minY = (int) Math.floor(box.minY);
        int minZ = (int) Math.floor(box.minZ);
        int maxX = (int) Math.floor(box.maxX);
        int maxY = (int) Math.floor(box.maxY);
        int maxZ = (int) Math.floor(box.maxZ);

        // Перебираем все блоки хитбокса и проверяем пересечение
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (affectedBlocks.contains(new BlockPos(x, y, z))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Проверяет, может ли магия пройти через данный блок.
     *
     * Блок считается проходимым, если он:
     * - воздух (isAir), ИЛИ
     * - не имеет твёрдой коллизии (например, трава, цветы, факелы, вода)
     *
     * Твёрдые блоки (камень, дерево, стекло и т.д.) блокируют распространение.
     *
     * @param level Мир
     * @param pos   Позиция блока
     * @return true если магия может пройти через этот блок
     */
    public static boolean isPassable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || !state.blocksMotion() || state.getCollisionShape(level, pos, CollisionContext.empty()).isEmpty();
    }

    // ==========================================
    //   1. СФЕРА (Sphere) — например, Fireball
    // ==========================================

    /**
     * Рассчитывает область сферы с учётом преград.
     *
     * Алгоритм (BFS):
     * 1. Начинаем с блока, содержащего центр сферы
     * 2. Для каждого блока проверяем его 6 соседей (вверх/вниз/влево/вправо/вперёд/назад)
     * 3. Сосед добавляется в область ТОЛЬКО если:
     *    a) Он в пределах радиуса (расстояние от центра его ≤ radiusBlocks)
     *    b) Он проходим (не стена)
     *    c) Он ещё не был посещён
     *
     * Это означает: если между центром и точкой стена — магия обогнёт её (BFS),
     * но только если есть путь. Если стена замкнута — магия не пройдёт.
     *
     *       Вид сверху (радиус 3):
     *             X X X
     *           X X X X X
     *         X X X O X X X    O = центр
     *           X X X X X
     *             X X X
     *
     * @param level        Мир (для проверки стен)
     * @param origin       Центр сферы (мировые координаты, может быть дробным)
     * @param radiusBlocks Радиус в блоках
     * @return Набор задетых блоков
     */
    public static Set<BlockPos> calculateSphere(Level level, Vec3 origin, double radiusBlocks) {
        return calculateSphere(level, origin, radiusBlocks, true);
    }

    public static Set<BlockPos> calculateSphere(Level level, Vec3 origin, double radiusBlocks, boolean debugVisualize) {
        Set<BlockPos> reachable = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();
        Map<BlockPos, Integer> distMap = new HashMap<>();

        // Стартовый блок — тот, в котором находится центр сферы
        BlockPos start = BlockPos.containing(origin);
        reachable.add(start);
        queue.add(start);
        distMap.put(start, 0);

        // БАГФИКС: Ранее maxSteps = ceil(radiusBlocks) обрезал диагонали сферы в октаэдр, т.к. манхэттенская дистанция по 6 соседям до диагонали сферы достигает sqrt(3)*R.
        // ПРИЧИНА: Ограничение шагов BFS по манхэттенскому расстоянию было меньше манхэттенской длины диагонального пути внутри радиуса.
        int maxSteps = (int) Math.ceil(radiusBlocks * 2.0) + 2;

        while (!queue.isEmpty()) {
            BlockPos curr = queue.poll();
            int d = distMap.get(curr);
            if (d >= maxSteps) continue;

            // Проверяем 6 соседей (по всем направлениям)
            for (Direction dir : Direction.values()) {
                BlockPos next = curr.relative(dir);
                if (!reachable.contains(next)) {
                    // Расстояние от центра сферы до центра соседнего блока
                    double dx = next.getX() + 0.5 - origin.x;
                    double dy = next.getY() + 0.5 - origin.y;
                    double dz = next.getZ() + 0.5 - origin.z;

                    // Проверяем: блок в пределах радиуса И проходим
                    if (dx * dx + dy * dy + dz * dz <= radiusBlocks * radiusBlocks) {
                        if (isPassable(level, next)) {
                            reachable.add(next);
                            distMap.put(next, d + 1);
                            queue.add(next);
                        }
                    }
                }
            }
        }
        if (debugVisualize) placeDebugGlass(level, reachable);
        return reachable;
    }

    // ==========================================
    //   2. ЛИНИЯ (Line) — например, Lightning Bolt
    // ==========================================

    /**
     * Рассчитывает область линии (луча) с учётом преград.
     *
     * Линия — это вытянутый прямоугольный параллелепипед (коробка)
     * вдоль заданного направления. Имеет длину, ширину и высоту поперечного сечения.
     *
     * Пример: Lightning Bolt 20 блоков длиной, 1 блок шириной, 1 блок высотой:
     *
     *     Вид сбоку:           Вид сверху:
     *     ████████████████      O═══════════════════>
     *     O═══════════════>     (O = начало, > = направление)
     *
     * Алгоритм:
     * 1. Для каждого блока-кандидата вычисляем его проекцию на ось линии
     *    (скалярное произведение с нормализованным direction)
     * 2. Проекция должна быть в пределах [0, lengthBlocks] (впереди, не позади)
     * 3. Перпендикулярное расстояние от оси линии должно быть ≤ widthBlocks/2
     *    по горизонтали и ≤ heightBlocks/2 по вертикали
     * 4. BFS проверяет проходимость стен — линия обрывается у стены
     *
     * @param level        Мир
     * @param origin       Начальная точка линии (обычно позиция заклинателя)
     * @param direction    Направление линии (будет нормализовано внутри метода)
     * @param lengthBlocks Длина линии в блоках
     * @param widthBlocks  Ширина поперечного сечения в блоках (обычно 1)
     * @param heightBlocks Высота поперечного сечения в блоках (обычно 1)
     * @return Набор задетых блоков
     */
    public static Set<BlockPos> calculateLine(Level level, Vec3 origin,
                                               Vec3 direction, double lengthBlocks,
                                               double widthBlocks, double heightBlocks) {
        return calculateLine(level, origin, direction, lengthBlocks, widthBlocks, heightBlocks, true);
    }

    public static Set<BlockPos> calculateLine(Level level, Vec3 origin,
                                               Vec3 direction, double lengthBlocks,
                                               double widthBlocks, double heightBlocks,
                                               boolean debugVisualize) {
        Set<BlockPos> reachable = new HashSet<>();

        // Нормализуем вектор направления (делаем длину = 1)
        Vec3 dir = direction.normalize();

        // Вычисляем два перпендикулярных вектора для определения поперечного сечения
        // Они нужны чтобы измерить "отклонение" блока от оси линии по ширине и высоте
        //
        // right = горизонтальный перпендикуляр (лево-право относительно направления)
        // up    = вертикальный перпендикуляр (вверх-вниз)
        Vec3 up;
        Vec3 right;

        // Если направление почти вертикальное — используем другую опорную ось
        if (Math.abs(dir.y) > 0.99) {
            // Линия направлена вверх/вниз → берём X как "правый" вектор
            right = new Vec3(1, 0, 0);
            up = dir.cross(right).normalize();
            right = up.cross(dir).normalize();
        } else {
            // Стандартный случай: мировая ось Y — "вверх"
            Vec3 worldUp = new Vec3(0, 1, 0);
            right = dir.cross(worldUp).normalize();      // перпендикуляр вправо
            up = right.cross(dir).normalize();            // перпендикуляр вверх
        }

        double halfWidth = widthBlocks / 2.0;
        double halfHeight = heightBlocks / 2.0;

        // BFS от начальной точки
        Queue<BlockPos> queue = new LinkedList<>();
        BlockPos start = BlockPos.containing(origin);
        reachable.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockPos curr = queue.poll();

            for (Direction face : Direction.values()) {
                BlockPos next = curr.relative(face);
                if (reachable.contains(next)) continue;

                // Вектор от начала линии до центра рассматриваемого блока
                Vec3 toBlock = new Vec3(
                        next.getX() + 0.5 - origin.x,
                        next.getY() + 0.5 - origin.y,
                        next.getZ() + 0.5 - origin.z
                );

                // Проекция на ось линии (скалярное произведение)
                // along = расстояние вдоль линии от начала
                double along = toBlock.dot(dir);

                // Проверка: блок должен быть ВПЕРЕДИ начала и НЕ дальше длины
                if (along < -0.5 || along > lengthBlocks + 0.5) continue;

                // Отклонение по горизонтали (перпендикулярно линии, в плоскости земли)
                double sideways = Math.abs(toBlock.dot(right));
                if (sideways > halfWidth + 0.5) continue;

                // Отклонение по вертикали (перпендикулярно линии, вверх-вниз)
                double vertical = Math.abs(toBlock.dot(up));
                if (vertical > halfHeight + 0.5) continue;

                // Проходимость стены
                if (isPassable(level, next)) {
                    reachable.add(next);
                    queue.add(next);
                }
                // Если блок твёрдый — линия обрывается в этом направлении
                // (BFS просто не добавляет его, и дальше не идёт)
            }
        }

        if (debugVisualize) placeDebugGlass(level, reachable);
        return reachable;
    }

    // ==========================================
    //   3. КУБ (Cube) — например, Darkness, Fog Cloud
    // ==========================================

    /**
     * Рассчитывает область куба с учётом преград.
     *
     * Куб задаётся центром и расстоянием от центра до любой грани (halfSize).
     * Сторона куба = halfSize * 2.
     *
     * Пример: halfSize = 3 → куб 6×6×6 с центром в origin:
     *
     *     Вид сбоку (Y/Z):       Вид сверху (X/Z):
     *     ┌──────────┐            ┌──────────┐
     *     │          │            │          │
     *     │    O     │            │    O     │
     *     │          │            │          │
     *     └──────────┘            └──────────┘
     *     O = центр, грани на расстоянии halfSize
     *
     * Алгоритм (BFS):
     * 1. Начинаем из центрального блока
     * 2. Для каждого соседа проверяем, что он в пределах куба:
     *    |dx| ≤ halfSize, |dy| ≤ halfSize, |dz| ≤ halfSize
     * 3. И что он проходим (не стена)
     *
     * @param level     Мир
     * @param origin    Центр куба (мировые координаты)
     * @param halfSize  Расстояние от центра до грани в блоках
     * @return Набор задетых блоков
     */
    public static Set<BlockPos> calculateCube(Level level, Vec3 origin, double halfSize) {
        return calculateCube(level, origin, halfSize, true);
    }

    public static Set<BlockPos> calculateCube(Level level, Vec3 origin, double halfSize, boolean debugVisualize) {
        Set<BlockPos> reachable = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();

        BlockPos start = BlockPos.containing(origin);
        reachable.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockPos curr = queue.poll();

            for (Direction dir : Direction.values()) {
                BlockPos next = curr.relative(dir);
                if (reachable.contains(next)) continue;

                // Расстояние от центра куба до центра блока по каждой оси
                double dx = Math.abs(next.getX() + 0.5 - origin.x);
                double dy = Math.abs(next.getY() + 0.5 - origin.y);
                double dz = Math.abs(next.getZ() + 0.5 - origin.z);

                // Проверяем, что блок в пределах куба (по всем трём осям)
                // +0.5 — допуск, чтобы блоки на границе тоже считались задетыми
                if (dx <= halfSize + 0.5 && dy <= halfSize + 0.5 && dz <= halfSize + 0.5) {
                    if (isPassable(level, next)) {
                        reachable.add(next);
                        queue.add(next);
                    }
                }
            }
        }

        if (debugVisualize) placeDebugGlass(level, reachable);
        return reachable;
    }

    // ==========================================
    //   4. ЦИЛИНДР (Cylinder) — например, Flame Strike
    // ==========================================

    /**
     * Рассчитывает область вертикального цилиндра с учётом преград.
     *
     * Цилиндр — это столб с круглым основанием. Задаётся:
     * - Центр основания (origin) — нижняя точка цилиндра
     * - Радиус основания (radiusBlocks)
     * - Высота (heightBlocks) — вверх от origin
     *
     * Пример: Flame Strike (радиус 2, высота 8):
     *
     *     Вид сбоку:          Вид сверху:
     *     ┌────┐                X X X
     *     │    │              X X X X X
     *     │    │              X X O X X   O = центр основания
     *     │    │              X X X X X
     *     │    │                X X X
     *     │    │
     *     │    │
     *     └──O─┘
     *
     * Алгоритм (BFS):
     * 1. Начинаем из центра основания
     * 2. Проверяем горизонтальное расстояние (dx² + dz² ≤ r²) — круглое основание
     * 3. Проверяем вертикальный диапазон (0 ≤ dy ≤ height) — столб вверх
     * 4. Проверяем проходимость (стены блокируют)
     *
     * @param level        Мир
     * @param origin       Центр основания цилиндра (нижняя точка)
     * @param radiusBlocks Радиус основания в блоках
     * @param heightBlocks Высота цилиндра в блоках (вверх от origin)
     * @return Набор задетых блоков
     */
    public static Set<BlockPos> calculateCylinder(Level level, Vec3 origin,
                                                   double radiusBlocks, double heightBlocks) {
        return calculateCylinder(level, origin, radiusBlocks, heightBlocks, true);
    }

    public static Set<BlockPos> calculateCylinder(Level level, Vec3 origin,
                                                   double radiusBlocks, double heightBlocks,
                                                   boolean debugVisualize) {
        Set<BlockPos> reachable = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();

        BlockPos start = BlockPos.containing(origin);
        reachable.add(start);
        queue.add(start);

        double radiusSq = radiusBlocks * radiusBlocks;

        while (!queue.isEmpty()) {
            BlockPos curr = queue.poll();

            for (Direction dir : Direction.values()) {
                BlockPos next = curr.relative(dir);
                if (reachable.contains(next)) continue;

                // Горизонтальное расстояние от оси цилиндра (по X и Z)
                double dx = next.getX() + 0.5 - origin.x;
                double dz = next.getZ() + 0.5 - origin.z;
                double horizontalDistSq = dx * dx + dz * dz;

                // Вертикальное расстояние от основания
                double dy = next.getY() + 0.5 - origin.y;

                // Проверка: блок в пределах кругового основания
                if (horizontalDistSq > (radiusBlocks + 0.5) * (radiusBlocks + 0.5)) continue;

                // Проверка: блок в пределах высоты (от основания вверх)
                // -0.5 допуск снизу, +0.5 допуск сверху для блоков на границе
                if (dy < -0.5 || dy > heightBlocks + 0.5) continue;

                if (isPassable(level, next)) {
                    reachable.add(next);
                    queue.add(next);
                }
            }
        }

        if (debugVisualize) placeDebugGlass(level, reachable);
        return reachable;
    }

    // ==========================================
    //   5. КОНУС (Cone) — например, Cone of Cold, Burning Hands
    // ==========================================

    /**
     * Рассчитывает область конуса с учётом преград.
     *
     * Конус начинается из точки (origin) и расширяется в заданном направлении.
     * На каждом расстоянии d от начала, радиус конуса увеличивается пропорционально.
     *
     * По правилам D&D 5e: ширина конуса на расстоянии d от начала = d.
     * Это значит, что конус имеет угол раскрытия ~53° (полный) / ~26.5° (от оси).
     *
     * Пример: Burning Hands (длина 3 блока):
     *
     *     Вид сверху:
     *           X X X X X X X
     *         X X X X X X X
     *       O → X X X X X         O = кастер, → = направление
     *         X X X X X X X
     *           X X X X X X X
     *
     * Алгоритм:
     * 1. Для каждого блока-кандидата вычисляем:
     *    a) Проекцию на ось конуса (along) — расстояние вдоль направления
     *    b) Перпендикулярное расстояние от оси (perpendicular)
     * 2. Блок задет если:
     *    - along ∈ [0, rangeBlocks] (впереди, не позади)
     *    - perpendicular ≤ along * tan(halfAngle) (внутри раскрытия конуса)
     * 3. BFS обеспечивает блокировку стенами
     *
     * @param level        Мир
     * @param origin       Вершина конуса (позиция заклинателя)
     * @param direction    Направление конуса (будет нормализовано)
     * @param rangeBlocks  Длина конуса (расстояние от вершины до основания) в блоках
     * @param halfAngleDeg Половина угла раскрытия конуса в градусах.
     *                     По D&D 5e: конус с шириной = дальности → halfAngle ≈ 26.57°.
     *                     Для Burning Hands (15фт конус) обычно ~26.57°.
     *                     Для широкого конуса можно увеличить до 30-45°.
     * @return Набор задетых блоков
     */
    public static Set<BlockPos> calculateCone(Level level, Vec3 origin,
                                               Vec3 direction, double rangeBlocks,
                                               double halfAngleDeg) {
        return calculateCone(level, origin, direction, rangeBlocks, halfAngleDeg, true);
    }

    public static Set<BlockPos> calculateCone(Level level, Vec3 origin,
                                               Vec3 direction, double rangeBlocks,
                                               double halfAngleDeg, boolean debugVisualize) {
        Set<BlockPos> reachable = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();

        // Нормализуем направление
        Vec3 dir = direction.normalize();

        // Вычисляем тангенс половины угла раскрытия
        // tan(halfAngle) определяет, насколько быстро расширяется конус
        // При halfAngle = 26.57°, tan = 0.5, и на расстоянии d радиус = d * 0.5
        // При halfAngle = 45°, tan = 1.0, и радиус = d (D&D 5e стандарт)
        double tanHalfAngle = Math.tan(Math.toRadians(halfAngleDeg));

        // Косинус половины угла — для быстрой проверки через скалярное произведение
        // cos(halfAngle) = порог: если cos(угла между вектором и осью) >= cosHalfAngle,
        // то точка внутри конуса
        double cosHalfAngle = Math.cos(Math.toRadians(halfAngleDeg));

        BlockPos start = BlockPos.containing(origin);
        reachable.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockPos curr = queue.poll();

            for (Direction face : Direction.values()) {
                BlockPos next = curr.relative(face);
                if (reachable.contains(next)) continue;

                // Вектор от вершины конуса до центра проверяемого блока
                Vec3 toBlock = new Vec3(
                        next.getX() + 0.5 - origin.x,
                        next.getY() + 0.5 - origin.y,
                        next.getZ() + 0.5 - origin.z
                );

                double dist = toBlock.length();

                // Пропускаем слишком далёкие блоки (за пределами длины конуса)
                // +0.71 — допуск для диагонали блока (sqrt(0.5²+0.5²) ≈ 0.71)
                if (dist > rangeBlocks + 0.71) continue;

                // Пропускаем блок в самом начале (dist ≈ 0) — он всегда задет
                if (dist < 0.01) {
                    if (isPassable(level, next)) {
                        reachable.add(next);
                        queue.add(next);
                    }
                    continue;
                }

                // Проекция на ось конуса (скалярное произведение)
                // along > 0 означает "впереди" по направлению конуса
                double along = toBlock.dot(dir);

                // Блок должен быть впереди (не позади кастера)
                if (along < -0.5) continue;

                // Угловая проверка: косинус угла между осью конуса и вектором к блоку
                // Чем ближе к 1.0 — тем ближе к оси. Чем ближе к 0.0 — тем дальше от оси.
                double cosAngle = along / dist;

                // Блок внутри конуса если угол отклонения ≤ halfAngle
                // (то есть cos(угла) ≥ cos(halfAngle)).
                // Близко к вершине (dist < 2.0) пропускаем проверку угла, чтобы BFS мог пойти по диагонали.
                boolean inCone = (dist < 2.0) || (cosAngle >= cosHalfAngle - 0.01);
                if (inCone) {
                    if (isPassable(level, next)) {
                        reachable.add(next);
                        queue.add(next);
                    }
                }
            }
        }

        if (debugVisualize) placeDebugGlass(level, reachable);
        return reachable;
    }

    // ==========================================
    //         ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ
    // ==========================================

    /**
     * Находит всех LivingEntity в заданном наборе блоков.
     *
     * Удобный метод для использования в заклинаниях:
     * 1. Рассчитать область (calculateSphere/calculateLine/...)
     * 2. Найти всех задетых существ этим методом
     *
     * @param level          Мир
     * @param affectedBlocks Набор задетых блоков (результат calculate* метода)
     * @param exclude        Сущность, которую нужно исключить (обычно заклинатель). Может быть null.
     * @return Список задетых сущностей
     */
    public static List<LivingEntity> findAffectedEntities(Level level,
                                                           Set<BlockPos> affectedBlocks,
                                                           LivingEntity exclude) {
        if (affectedBlocks.isEmpty()) return List.of();

        // Вычисляем AABB, охватывающий все задетые блоки — для быстрого поиска сущностей
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (BlockPos pos : affectedBlocks) {
            if (pos.getX() < minX) minX = pos.getX();
            if (pos.getY() < minY) minY = pos.getY();
            if (pos.getZ() < minZ) minZ = pos.getZ();
            if (pos.getX() > maxX) maxX = pos.getX();
            if (pos.getY() > maxY) maxY = pos.getY();
            if (pos.getZ() > maxZ) maxZ = pos.getZ();
        }

        // Расширяем bounding box на 1 блок в каждую сторону, чтобы поймать
        // сущностей, стоящих на краю области
        AABB searchBox = new AABB(minX - 1, minY - 1, minZ - 1,
                maxX + 2, maxY + 2, maxZ + 2);

        List<LivingEntity> result = new ArrayList<>();

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (entity == exclude) continue;
            if (entity.isRemoved()) continue;
            if (!entity.isAlive()) continue;

            if (isEntityAffected(entity, affectedBlocks)) {
                result.add(entity);
            }
        }

        return result;
    }

    /**
     * Вычисляет направление взгляда игрока на горизонтальной плоскости (без учёта наклона вверх/вниз).
     * Полезно для конусов и линий, которые должны быть "горизонтальными".
     *
     * @param lookVec Вектор взгляда игрока (обычно player.getLookAngle())
     * @return Нормализованный горизонтальный вектор направления
     */
    public static Vec3 getHorizontalDirection(Vec3 lookVec) {
        Vec3 horizontal = new Vec3(lookVec.x, 0, lookVec.z);
        if (horizontal.lengthSqr() < 0.001) {
            // Игрок смотрит строго вверх или вниз — используем направление "вперёд" по Z
            return new Vec3(0, 0, 1);
        }
        return horizontal.normalize();
    }

    // ==========================================
    //   6. СТЕНА (Wall) — например, Wall of Fire, Wall of Stone
    // ==========================================

    /**
     * Находит блок поверхности (земли) в заданной горизонтальной позиции (x, z),
     * сканируя вверх и вниз от стартовой высоты startY.
     */
    private static BlockPos findGround(Level level, double x, double startY, double z) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        int iyStart = (int) Math.floor(startY);

        // Ищем в пределах 8 блоков вверх и вниз
        for (int dy = 0; dy <= 8; dy++) {
            // Сначала проверяем вниз (обычный случай)
            BlockPos posDown = new BlockPos(ix, iyStart - dy, iz);
            if (!isPassable(level, posDown) && isPassable(level, posDown.above())) {
                return posDown.above();
            }
            // Затем вверх
            BlockPos posUp = new BlockPos(ix, iyStart + dy, iz);
            if (!isPassable(level, posUp) && isPassable(level, posUp.above())) {
                return posUp.above();
            }
        }
        return null;
    }

    /**
     * Рассчитывает область стены от point1 к point2 с учётом высоты, ширины и рельефа.
     *
     * Правила:
     * 1. Строится только на блоках (на земле), в воздухе висеть не может.
     * 2. Если перепад высоты земли (Y) между соседними шагами вдоль стены
     *    равен или больше высоты стены (heightBlocks), строительство этого ряда прекращается.
     * 3. Каждый продольный ряд (при ширине > 1) рассчитывается независимо.
     *
     * @param level        Мир
     * @param point1       Начальная точка стены
     * @param point2       Конечная точка стены
     * @param maxLength    Максимальная длина стены в блоках
     * @param widthBlocks  Ширина (толщина) стены в блоках
     * @param heightBlocks Высота стены в блоках
     * @return Набор задетых блоков
     */
    public static Set<BlockPos> calculateWall(Level level, Vec3 point1, Vec3 point2,
                                               double maxLength, double widthBlocks, double heightBlocks) {
        return calculateWall(level, point1, point2, maxLength, widthBlocks, heightBlocks, true);
    }

    public static Set<BlockPos> calculateWall(Level level, Vec3 point1, Vec3 point2,
                                               double maxLength, double widthBlocks, double heightBlocks,
                                               boolean debugVisualize) {
        Set<BlockPos> affectedBlocks = new HashSet<>();
        if (heightBlocks <= 0) return affectedBlocks;

        Vec3 dir = new Vec3(point2.x - point1.x, 0, point2.z - point1.z);
        double dist = dir.length();
        if (dist < 0.01) return affectedBlocks;
        dir = dir.normalize();

        Vec3 right = new Vec3(-dir.z, 0, dir.x).normalize();
        double actualLength = Math.min(dist, maxLength);
        int steps = (int) Math.ceil(actualLength);

        // Рассчитываем смещения по ширине для каждого ряда
        List<Double> offsets = new ArrayList<>();
        double halfW = widthBlocks / 2.0;
        if (widthBlocks <= 1.0) {
            offsets.add(0.0);
        } else {
            for (double w = -halfW + 0.5; w <= halfW + 0.01; w += 1.0) {
                offsets.add(w);
            }
        }

        // Для каждого ряда строим стену по шагам
        for (double w : offsets) {
            Integer prevY = null;
            boolean rowBroken = false;

            for (int step = 0; step <= steps; step++) {
                if (rowBroken) break;

                double l = Math.min(step, actualLength);
                Vec3 pt = point1.add(dir.scale(l)).add(right.scale(w));

                BlockPos groundBase = findGround(level, pt.x, point1.y, pt.z);
                if (groundBase == null) {
                    rowBroken = true;
                    break;
                }

                if (prevY != null) {
                    int diffY = Math.abs(groundBase.getY() - prevY);
                    if (diffY >= heightBlocks) {
                        rowBroken = true;
                        break;
                    }
                }

                prevY = groundBase.getY();

                // Заполняем вертикальную колонну стены
                for (int h = 0; h < (int) Math.ceil(heightBlocks); h++) {
                    BlockPos wallPos = groundBase.above(h);
                    if (h > 0 && !isPassable(level, wallPos)) {
                        break; // упёрлись в потолок
                    }
                    affectedBlocks.add(wallPos);
                }
            }
        }

        if (debugVisualize) placeDebugGlass(level, affectedBlocks);
        return affectedBlocks;
    }
}
