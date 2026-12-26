package com.studentphone.school;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What the admin tablet can ask for. */
public enum AdminAction implements StringRepresentable {
    CREATE, EDIT, ADD_POINTS, REMOVE_POINTS, SET_POINTS, TEACHER_ON, TEACHER_OFF, GIVE_PHONE, A_WINS, B_WINS, REFUND;

    public static final Codec<AdminAction> CODEC = StringRepresentable.fromEnum(AdminAction::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
