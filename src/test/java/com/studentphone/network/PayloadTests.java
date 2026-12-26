package com.studentphone.network;

import com.studentphone.StudentPhone;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder(StudentPhone.MODID)
@PrefixGameTestTemplate(false)
public class PayloadTests {
    /** What the tablet sends to change a VIP list arrives unchanged. */
    @GameTest(template = "empty")
    public static void doorEditSurvivesTheWire(GameTestHelper h) {
        var sent = new Payloads.DoorEdit(GlobalPos.of(h.getLevel().dimension(), new BlockPos(370, 106, -635)), "", 0, 0,
                Optional.of(UUID.randomUUID()));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        Payloads.DoorEdit.KIND.codec().encode(buf, sent);
        h.assertValueEqual(Payloads.DoorEdit.KIND.codec().decode(buf), sent, "door edit");
        h.succeed();
    }
}
