plugins {
    id("dev.kikugie.stonecutter")
    id("dev.kikugie.loom-back-compat") apply false
    id("net.neoforged.moddev") version "2.0.152" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.152" apply false
}

stonecutter active "1.21.1-neoforge"

stonecutter parameters {
    val loader = current.project.substringAfterLast('-')
    val modern = current.parsed >= "26"

    constants.match(loader, "fabric", "neoforge", "forge")
    // Create Fly, the Fabric port of Create for 26.x, keeps client code apart and uses its own package
    constants["fly"] = modern && loader == "fabric"

    replacements {
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
        }
        string(current.parsed < "1.21") {
            replace("ModConfigSpec", "ForgeConfigSpec")
            replace("TransparentBlock", "GlassBlock")
        }
        string(current.parsed >= "26.3") {
            replace("ms.mulPose(", "ms.rotate(")
            replace("PushReaction.DESTROY", "PushReaction.POPPED")
            replace("ModConfig.Type.SERVER", "ModConfig.Type.SYNCED")
        }
        string(modern && loader == "neoforge") {
            replace("net.createmod.catnip.lang.FontHelper", "net.createmod.catnip.api.client.lang.FontHelper")
        }
        string(modern && loader == "fabric") {
            replace("com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour", "com.zurrtum.create.api.behaviour.BlockEntityBehaviour")
            replace("com.simibubi.create", "com.zurrtum.create")
        }
    }
}
