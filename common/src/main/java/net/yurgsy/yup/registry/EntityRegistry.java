package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.entity.custom.SeatEntity;
import net.yurgsy.yup.entity.custom.ThrownPlushEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import java.util.function.Supplier;

public final class EntityRegistry {
    private EntityRegistry() {}

    public static void init() {}

    private static final String SEAT_ID = "seat";
    private static final String THROWN_PLUSH_ID = "thrown_pokedoll";

    public static final Supplier<EntityType<SeatEntity>> SEAT_ENTITY = Yup.COMMON_PLATFORM.registerEntity(
            SEAT_ID,
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.001f, 0.001f)
                    .noSummon()
                    .noSave()
                    .fireImmune()
                    .build(SEAT_ID)
    );

    /**
     * A pokedoll in flight after right-clicking a throwable doll (doll + snowball recipe). Sized and
     * tracked exactly like a vanilla snowball; the doll stack rides the entity's synched item, and
     * impact handling (place / drop / head-equip) lives in {@link ThrownPlushEntity}.
     */
    public static final Supplier<EntityType<ThrownPlushEntity>> THROWN_PLUSH_ENTITY = Yup.COMMON_PLATFORM.registerEntity(
            THROWN_PLUSH_ID,
            () -> EntityType.Builder.<ThrownPlushEntity>of(ThrownPlushEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build(THROWN_PLUSH_ID)
    );
}
