package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.aura.rotations.FunTimeRotation;
import dev.voltage.modules.impl.combat.aura.rotations.NeuroRotation;
import dev.voltage.modules.impl.combat.aura.rotations.ReallyWorldRotation;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.modules.impl.combat.aura.rotations.SnapRotation;
import dev.voltage.modules.impl.combat.aura.rotations.SpookyTimeRotation;
import dev.voltage.modules.impl.combat.aura.rotations.TestRotation;
import dev.voltage.utils.rotate.Rotation;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;

public class RotationController {
    private final Map<String, RotateModel> rotations = new HashMap<String, RotateModel>();
    private RotateModel currentRotation = null;
    private String currentMode = "";

    public RotationController() {
        this.registerRotation("ReallyWorld", new ReallyWorldRotation());
        this.registerRotation("SpookyTime", new SpookyTimeRotation());
        this.registerRotation("FunTime", new FunTimeRotation());
        this.registerRotation("Test", new TestRotation());
        this.registerRotation("Neuro", new NeuroRotation());
        this.registerRotation("Grim", new GrimRotation());
        this.registerRotation("Matrix", new MatrixRotation());
        this.registerRotation("HvH", new HvHRotation());
        this.registerRotation("\u0421\u043d\u0430\u043f", new SnapRotation());
    }

    public void registerRotation(String name, RotateModel rotation) {
        this.rotations.put(name, rotation);
    }

    public void setRotationMode(String mode) {
        if (this.currentMode.equals(mode)) {
            return;
        }
        if (this.currentRotation != null) {
            this.currentRotation.onDisable();
        }
        this.currentRotation = this.rotations.get(mode);
        if (this.currentRotation != null) {
            this.currentRotation.onEnable();
            this.currentMode = mode;
        }
    }

    public Rotation update(Rotation currentRotation, LivingEntity target) {
        if (this.currentRotation == null) {
            return currentRotation;
        }
        return this.currentRotation.update(currentRotation, target);
    }

    public String getCurrentMode() {
        return this.currentMode;
    }

    public RotateModel getCurrentRotation() {
        return this.currentRotation;
    }

    public boolean hasRotation(String name) {
        return this.rotations.containsKey(name);
    }

    public RotateModel getRotation(String name) {
        return this.rotations.get(name);
    }

    public void onEnable() {
        if (this.currentRotation != null) {
            this.currentRotation.onEnable();
        }
    }

    public void onDisable() {
        if (this.currentRotation != null) {
            this.currentRotation.onDisable();
        }
    }

    public void reset() {
        if (this.currentRotation != null) {
            this.currentRotation.onDisable();
        }
        this.currentRotation = null;
        this.currentMode = "";
    }
}
