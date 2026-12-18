package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.entity.As350Entity;
import com.nokosse.ultimaratio.entity.CaesarEntity;
import com.nokosse.ultimaratio.entity.HadesEntity;
import com.nokosse.ultimaratio.entity.VlMicaEntity;
import com.nokosse.ultimaratio.entity.KeraxEntity;
import com.nokosse.ultimaratio.entity.KeraxTruckEntity;
import com.nokosse.ultimaratio.entity.LeclercAzurEntity;
import com.nokosse.ultimaratio.entity.LoganSwarmEntity;
import com.nokosse.ultimaratio.entity.LeclercXlrEntity;
import com.nokosse.ultimaratio.entity.MambaEntity;
import com.nokosse.ultimaratio.entity.MambaRadarEntity;
import com.nokosse.ultimaratio.entity.Mq9ReaperEntity;
import com.nokosse.ultimaratio.entity.F35Entity;
import com.nokosse.ultimaratio.entity.RafaleEntity;
import com.nokosse.ultimaratio.entity.SampTNgEntity;
import com.nokosse.ultimaratio.entity.ServalDsaEntity;
import com.nokosse.ultimaratio.entity.ServalEntity;
import com.nokosse.ultimaratio.entity.ServalLadEntity;
import com.nokosse.ultimaratio.entity.ThundartEntity;
import com.nokosse.ultimaratio.entity.TigreEntity;
import com.nokosse.ultimaratio.entity.TriomphantEntity;
import com.nokosse.ultimaratio.entity.VbmrEntity;
import com.nokosse.ultimaratio.entity.VbmrMepacEntity;
import com.nokosse.ultimaratio.entity.Vsr700Entity;
import com.nokosse.ultimaratio.entity.Go12Entity;
import com.nokosse.ultimaratio.entity.projectile.Aster30MissileEntity;
import com.nokosse.ultimaratio.entity.projectile.HadesMissileEntity;
import com.nokosse.ultimaratio.entity.projectile.M51MissileEntity;
import com.nokosse.ultimaratio.entity.projectile.MeteorEntity;
import com.nokosse.ultimaratio.entity.projectile.MicaEntity;
import com.nokosse.ultimaratio.entity.projectile.ScalpEgEntity;
import com.nokosse.ultimaratio.entity.projectile.ThundartRocketEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, UltimaRatio.MODID);

    // --- vehicles: tracked far and every tick, like SBW's own -----------------------------------------------------

    public static final RegistryObject<EntityType<CaesarEntity>> CAESAR = vehicle("caesar", CaesarEntity::new, 4.5F, 3.4F);
    public static final RegistryObject<EntityType<MambaEntity>> MAMBA = vehicle("mamba", MambaEntity::new, 4.5F, 3.4F);
    public static final RegistryObject<EntityType<HadesEntity>> HADES = vehicle("hades", HadesEntity::new, 4.5F, 3.4F);
    public static final RegistryObject<EntityType<VlMicaEntity>> VL_MICA = vehicle("vl_mica", VlMicaEntity::new, 4.0F, 3.4F);
    public static final RegistryObject<EntityType<MambaRadarEntity>> MAMBA_RADAR = vehicle("mamba_radar", MambaRadarEntity::new, 4.5F, 3.4F);
    public static final RegistryObject<EntityType<SampTNgEntity>> SAMP_T_NG = vehicle("samp_t_ng", SampTNgEntity::new, 4.5F, 3.4F);
    public static final RegistryObject<EntityType<ThundartEntity>> THUNDART = vehicle("thundart", ThundartEntity::new, 4.5F, 3.4F);
    public static final RegistryObject<EntityType<KeraxTruckEntity>> RENAULT_KERAX = vehicle("renault_kerax", KeraxTruckEntity::new, 4.5F, 3.4F);
    /** Plain wheeled car: same entity as the Kerax, its own renderer (LoganRenderer). */
    public static final RegistryObject<EntityType<KeraxEntity>> RENAULT_LOGAN = vehicle("renault_logan", KeraxEntity::new, 2.2F, 1.9F);
    public static final RegistryObject<EntityType<LoganSwarmEntity>> LOGAN_SWARM = vehicle("logan_swarm", LoganSwarmEntity::new, 2.4F, 2.2F);
    public static final RegistryObject<EntityType<VbmrEntity>> VBMR = vehicle("vbmr", VbmrEntity::new, 4.0F, 3.2F);
    public static final RegistryObject<EntityType<VbmrEntity>> VAB_P = vehicle("vab_p", VbmrEntity::new, 4.2F, 3.5F);
    public static final RegistryObject<EntityType<com.nokosse.ultimaratio.entity.VabSanEntity>> VAB_SAN = vehicle("vab_san", com.nokosse.ultimaratio.entity.VabSanEntity::new, 4.2F, 3.5F);
    public static final RegistryObject<EntityType<ServalEntity>> SERVAL = vehicle("serval", ServalEntity::new, 3.6F, 3.0F);
    public static final RegistryObject<EntityType<ServalDsaEntity>> SERVAL_DSA = vehicle("serval_dsa", ServalDsaEntity::new, 3.6F, 3.0F);
    public static final RegistryObject<EntityType<ServalLadEntity>> SERVAL_LAD = vehicle("serval_lad", ServalLadEntity::new, 3.6F, 3.0F);
    /** Medical Griffon: the VAB-SAN's healing rear seats, one of them a stretcher. */
    public static final RegistryObject<EntityType<com.nokosse.ultimaratio.entity.VabSanEntity>> VBMR_SAN = vehicle("vbmr_san", com.nokosse.ultimaratio.entity.VabSanEntity::new, 4.0F, 3.2F);
    public static final RegistryObject<EntityType<VbmrMepacEntity>> VBMR_MEPAC = vehicle("vbmr_mepac", VbmrMepacEntity::new, 4.0F, 3.2F);
    public static final RegistryObject<EntityType<LeclercXlrEntity>> LECLERC_XLR = vehicle("leclerc_xlr", LeclercXlrEntity::new, 5.2F, 3.5F);
    public static final RegistryObject<EntityType<LeclercAzurEntity>> LECLERC_AZUR = vehicle("leclerc_azur", LeclercAzurEntity::new, 5.6F, 3.5F);
    public static final RegistryObject<EntityType<RafaleEntity>> RAFALE_C = vehicle("rafale_c", RafaleEntity::new, 3.375F, 2.625F);
    public static final RegistryObject<EntityType<F35Entity>> F35A = vehicle("f35a", F35Entity::new, 3.5F, 2.8F);
    public static final RegistryObject<EntityType<RafaleEntity>> EUROFIGHTER = vehicle("eurofighter", RafaleEntity::new, 3.5F, 2.8F);
    // same box as SBW's AC-130H
    public static final RegistryObject<EntityType<A400mEntity>> A400M = vehicle("a400m", A400mEntity::new, 12.5F, 7.5F);
    public static final RegistryObject<EntityType<As350Entity>> AS350 = vehicle("as350", As350Entity::new, 2.1F, 3.1F);
    public static final RegistryObject<EntityType<Vsr700Entity>> VSR700 = vehicle("vsr700", Vsr700Entity::new, 2.0F, 2.4F);
    /** Set down from Go12Item like SBW's mortar, so not in VEHICLES (no container crate). */
    public static final RegistryObject<EntityType<Go12Entity>> GO12 = vehicle("go12", Go12Entity::new, 0.8F, 1.7F);
    /** Set down from Bh3Item like SBW's drone, so not in VEHICLES. ~17 cm long. */
    public static final RegistryObject<EntityType<com.nokosse.ultimaratio.entity.Bh3Entity>> BH3 = vehicle("bh3", com.nokosse.ultimaratio.entity.Bh3Entity::new, 0.3F, 0.15F);
    public static final RegistryObject<EntityType<Mq9ReaperEntity>> MQ9_REAPER = vehicle("mq9_reaper", Mq9ReaperEntity::new, 3.0F, 2.5F);
    // 6 x 6: the hull amidships. Taller than TriomphantEntity.DIVED_DEPTH, or the boat could never count as dived.
    public static final RegistryObject<EntityType<TriomphantEntity>> TRIOMPHANT = vehicle("triomphant", TriomphantEntity::new, 6.0F, 6.0F);
    public static final RegistryObject<EntityType<TigreEntity>> TIGRE = vehicle("tigre", TigreEntity::new, 3.375F, 3.0F);

    // --- projectiles: same tracking, plus velocity updates so they fly smoothly on clients ------------------------

    public static final RegistryObject<EntityType<Aster30MissileEntity>> ASTER_30_MISSILE = projectile("aster_30_missile", Aster30MissileEntity::new, 0.5F);
    public static final RegistryObject<EntityType<MicaEntity>> MICA = projectile("mica", MicaEntity::new, 0.5F);
    public static final RegistryObject<EntityType<MeteorEntity>> METEOR = projectile("meteor", MeteorEntity::new, 0.5F);
    public static final RegistryObject<EntityType<ThundartRocketEntity>> THUNDART_ROCKET = projectile("thundart_rocket", ThundartRocketEntity::new, 0.6F);
    public static final RegistryObject<EntityType<HadesMissileEntity>> HADES_MISSILE = projectile("hades_missile", HadesMissileEntity::new, 1.0F);
    public static final RegistryObject<EntityType<M51MissileEntity>> M51_MISSILE = projectile("m51_missile", M51MissileEntity::new, 1.0F);
    public static final RegistryObject<EntityType<com.nokosse.ultimaratio.entity.AirdropCrateEntity>> AIRDROP_CRATE =
            projectile("airdrop_crate", com.nokosse.ultimaratio.entity.AirdropCrateEntity::new, 2.0F, 37F / 16F);
    public static final RegistryObject<EntityType<com.nokosse.ultimaratio.entity.VehicleChuteEntity>> VEHICLE_CHUTE =
            projectile("vehicle_chute", com.nokosse.ultimaratio.entity.VehicleChuteEntity::new, 0.5F);
    public static final RegistryObject<EntityType<ScalpEgEntity>> SCALP_EG = projectile("scalp_eg", ScalpEgEntity::new, 1.0F);
    public static final RegistryObject<EntityType<com.nokosse.ultimaratio.entity.projectile.Agm88Entity>> AGM_88 =
            projectile("agm_88", com.nokosse.ultimaratio.entity.projectile.Agm88Entity::new, 0.5F);

    /** Every vehicle, in the order of the creative tab (by role: artillery and air defence, land, air, drones, sea). */
    public static final List<RegistryObject<? extends EntityType<?>>> VEHICLES = List.of(
            CAESAR, MAMBA, VL_MICA, HADES, MAMBA_RADAR, SAMP_T_NG, THUNDART, RENAULT_KERAX, RENAULT_LOGAN, LOGAN_SWARM,
            VBMR, VBMR_SAN, VBMR_MEPAC, VAB_P, VAB_SAN, SERVAL, SERVAL_DSA, SERVAL_LAD, LECLERC_XLR, LECLERC_AZUR,
            RAFALE_C, F35A, EUROFIGHTER, A400M, TIGRE, AS350, VSR700, MQ9_REAPER, TRIOMPHANT
    );

    private static <T extends Entity> RegistryObject<EntityType<T>> vehicle(String name, EntityType.EntityFactory<T> factory,
                                                                           float width, float height) {
        return REGISTRY.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .setTrackingRange(512)
                .setUpdateInterval(1)
                .fireImmune()
                .sized(width, height)
                .build(name));
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> projectile(String name, EntityType.EntityFactory<T> factory,
                                                                              float size) {
        return projectile(name, factory, size, size);
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> projectile(String name, EntityType.EntityFactory<T> factory,
                                                                              float width, float height) {
        return REGISTRY.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .setTrackingRange(512)
                .setUpdateInterval(1)
                .setShouldReceiveVelocityUpdates(true)
                .fireImmune()
                .sized(width, height)
                .build(name));
    }
}
