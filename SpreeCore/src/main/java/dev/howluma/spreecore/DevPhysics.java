package dev.howluma.spreecore;

import java.util.function.BiPredicate;

final class DevPhysics {
    static final DevPhysics.Vec ZERO = new DevPhysics.Vec(0.0, 0.0, 0.0);
    static final DevPhysics.Vec UP = new DevPhysics.Vec(0.0, 1.0, 0.0);
    static final double GUIDED_FLOOR_RETENTION = 0.97;
    static final double FLOOR_REST = 0.73;
    static final double GUIDE_TURN = Math.toRadians(25.0);
    static final double GUIDE_MIN_SPEED = 0.7;
    static final double GUIDE_ACCEL = 0.12;
    static final double REDIRECT_MIN_SPEED = 1.65;
    static final double REDIRECT_MAX_SPEED = 2.8;
    static final double TARGET_CLEARANCE = 0.53;
    static final double LOCK_RADIUS = 0.1;
    static final int LOCK_HOLD_TICKS = 8;
    static final int PULL_INPUT_GRACE = 5;
    static final double MOMENTUM_BOOST = 1.15;
    static final double MAX_MOMENTUM_JUMP = 3.8;

    static double clamp(double var0, double var2, double var4) {
        return Math.max(var2, Math.min(var4, var0));
    }

    static DevPhysics.Vec reflect(DevPhysics.Vec var0, DevPhysics.Vec var1, double var2) {
        var1 = var1.unit();
        double var4 = var0.dot(var1);
        return var4 < 0.0 ? var0.sub(var1.mul(2.0 * var4)).mul(var2) : var0;
    }

    static DevPhysics.Vec steer(DevPhysics.Vec var0, DevPhysics.Vec var1, double var2) {
        double var4 = var0.len();
        if (var4 < 1.0E-6) {
            return var1.unit().mul(0.45);
        }

        DevPhysics.Vec var6 = var0.unit();
        DevPhysics.Vec var7 = var1.unit();
        if (var7.len() < 1.0E-6) {
            return var0;
        }

        double var8 = clamp(var6.dot(var7), -1.0, 1.0);
        double var10 = Math.acos(var8);
        if (var10 <= var2) {
            return var7.mul(var4);
        }

        DevPhysics.Vec var12 = var7.sub(var6.mul(var8));
        if (var12.len() < 1.0E-6) {
            var12 = (Math.abs(var6.y()) < 0.95 ? UP : new DevPhysics.Vec(1.0, 0.0, 0.0)).cross(var6);
        }

        return var6.mul(Math.cos(var2)).add(var12.unit().mul(Math.sin(var2))).unit().mul(var4);
    }

    static DevPhysics.Vec guideTarget(DevPhysics.Vec var0, DevPhysics.Vec var1, DevPhysics.Vec var2) {
        DevPhysics.Vec var3 = var1.unit();
        double var4 = var2.sub(var0).len();
        double var6 = clamp(var4 * 0.18, 3.5, 8.0);
        return var0.add(var3.mul(var4 + var6));
    }

    static DevPhysics.Vec guide(DevPhysics.Vec var0, DevPhysics.Vec var1, DevPhysics.Vec var2, DevPhysics.Vec var3) {
        if (var2.len() < 1.0E-6) {
            return var0;
        }

        DevPhysics.Vec var4 = guideTarget(var1, var2, var3).sub(var3);
        double var5 = var0.len();
        double var7 = Math.min(2.8, Math.max(var5, Math.min(0.7, var5 + 0.12)));
        DevPhysics.Vec var9 = steer(var0, var4, GUIDE_TURN);
        return var9.unit().mul(var7);
    }

    static boolean overrideEngaged(boolean var0, int var1, int var2) {
        return var0 && pullInputFresh(var1, var2);
    }

    static boolean repeatedInput(int var0, int var1) {
        return var0 >= 0 && var1 - var0 >= 2;
    }

    static boolean lockRequested(int var0, int var1) {
        return var0 >= 0 && var1 - var0 >= 8;
    }

    static DevPhysics.Vec surfaceTarget(DevPhysics.Vec var0, DevPhysics.Vec var1) {
        return var0.add(var1.unit().mul(0.53));
    }

    static DevPhysics.Vec redirect(DevPhysics.Vec var0, DevPhysics.Vec var1, DevPhysics.Vec var2, DevPhysics.Vec var3) {
        if (var3 == null) {
            return var0;
        }

        DevPhysics.Vec var4 = var3.sub(var1);
        if (var4.len() < 1.0E-6) {
            return var0;
        }

        double var5 = clamp(var0.len(), 1.65, 2.8);
        return var4.unit().mul(var5);
    }

    static DevPhysics.Vec lockVelocity(DevPhysics.Vec var0, DevPhysics.Vec var1) {
        DevPhysics.Vec var2 = var1.sub(var0);
        double var3 = var2.len();
        if (var3 < 1.0E-6) {
            return ZERO;
        } else {
            return var3 <= 0.1 ? var2 : var2.unit().mul(Math.min(2.8, var3 * 0.7));
        }
    }

    static boolean positionLock(DevPhysics.Vec var0, int var1, int var2) {
        return var0 != null && repeatedInput(var1, var2) && lockRequested(var1, var2);
    }

    static DevPhysics.Vec overrideVelocity(
        DevPhysics.Vec var0,
        DevPhysics.Vec var1,
        DevPhysics.Vec var2,
        DevPhysics.Vec var3,
        DevPhysics.Vec var4,
        int var5,
        int var6
    ) {
        if (var4 == null) {
            return guide(var0, var1, var2, var3);
        } else if (positionLock(var4, var5, var6)) {
            return lockVelocity(var3, var4);
        } else {
            return repeatedInput(var5, var6) ? redirect(var0, var3, var2, var4) : var0;
        }
    }

    static boolean arrived(DevPhysics.Vec var0, DevPhysics.Vec var1) {
        return var1 != null && var1.sub(var0).len() < 1.0E-5;
    }

    static double loadedRayDistance(
        DevPhysics.Vec var0, DevPhysics.Vec var1, int var2, int var3, BiPredicate<Integer, Integer> var4
    ) {
        DevPhysics.Vec var5 = var1.unit();
        if (var5.len() < 1.0E-9) {
            return 0.0;
        }

        double var6 = Double.POSITIVE_INFINITY;
        if (var5.y() > 1.0E-9) {
            var6 = (var3 - var0.y()) / var5.y();
        } else if (var5.y() < -1.0E-9) {
            var6 = (var2 - var0.y()) / var5.y();
        } else if (var0.y() < var2 || var0.y() >= var3) {
            return 0.0;
        }

        if (var6 <= 0.0) {
            return 0.0;
        }

        int var8 = (int)Math.floor(var0.x()) >> 4;
        int var9 = (int)Math.floor(var0.z()) >> 4;
        if (!var4.test(var8, var9)) {
            return 0.0;
        }

        int var10 = var5.x() > 1.0E-9 ? 1 : (var5.x() < -1.0E-9 ? -1 : 0);
        int var11 = var5.z() > 1.0E-9 ? 1 : (var5.z() < -1.0E-9 ? -1 : 0);
        double var12 = var10 == 0 ? Double.POSITIVE_INFINITY : ((var10 > 0 ? var8 + 1 : var8) * 16.0 - var0.x()) / var5.x();
        double var14 = var11 == 0 ? Double.POSITIVE_INFINITY : ((var11 > 0 ? var9 + 1 : var9) * 16.0 - var0.z()) / var5.z();
        double var16 = var10 == 0 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(var5.x());
        double var18 = var11 == 0 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(var5.z());

        while (Math.min(var12, var14) < var6) {
            double var20 = Math.min(var12, var14);
            boolean var22 = var12 <= var14;
            boolean var23 = var14 <= var12;
            if (var22 && var23 && (!var4.test(var8 + var10, var9) || !var4.test(var8, var9 + var11))) {
                return Math.max(0.0, var20 - 0.001);
            }

            if (var22) {
                var8 += var10;
                var12 += var16;
            }

            if (var23) {
                var9 += var11;
                var14 += var18;
            }

            if (!var4.test(var8, var9)) {
                return Math.max(0.0, var20 - 0.001);
            }
        }

        return Math.max(0.0, var6 - 0.001);
    }

    static boolean guidedFloor(boolean var0, DevPhysics.Vec var1) {
        return var0 && var1.y() > 0.5;
    }

    static DevPhysics.Vec collisionVelocity(DevPhysics.Vec var0, DevPhysics.Vec var1, boolean var2) {
        if (!guidedFloor(var2, var1)) {
            return reflect(var0, var1, 0.73).cap(2.8);
        }

        DevPhysics.Vec var3 = var1.unit();
        double var4 = var0.dot(var3);
        if (var4 >= 0.0) {
            return var0;
        }

        DevPhysics.Vec var6 = var0.sub(var3.mul(var4)).mul(0.97);
        double var7 = -var4 * 0.73;
        return var6.add(var3.mul(var7 < 0.12 ? 0.0 : var7)).cap(2.8);
    }

    static DevPhysics.Vec remainingGlide(DevPhysics.Vec var0, double var1, double var3) {
        return var3 < 1.0E-6 ? ZERO : var0.mul(clamp(1.0 - var1 / var3, 0.0, 1.0));
    }

    static double charge(int var0) {
        return clamp(var0 / 25.0, 0.0, 1.0);
    }

    static DevPhysics.Vec launch(DevPhysics.Vec var0, DevPhysics.Vec var1, double var2) {
        return var0.unit().mul(0.55 + 1.65 * var2).add(var1.mul(0.35)).cap(2.8);
    }

    static DevPhysics.Vec recoil(DevPhysics.Vec var0, DevPhysics.Vec var1, double var2) {
        DevPhysics.Vec var4 = var0.unit();
        double var5 = 0.1 + 0.32 * var2;
        DevPhysics.Vec var7 = var1.add(var4.mul(-var5));
        if (var4.y() > 0.0) {
            double var8 = var4.y() * (0.18 + 0.42 * var2);
            var7 = new DevPhysics.Vec(var7.x(), var7.y() - var8, var7.z());
            if (var4.y() >= 0.65) {
                var7 = new DevPhysics.Vec(var7.x(), Math.min(var7.y(), -var4.y() * (0.18 + 0.52 * var2)), var7.z());
            }
        }

        return var7.cap(3.0);
    }

    static boolean recoilLandingProtection(DevPhysics.Vec var0, DevPhysics.Vec var1, boolean var2) {
        double var3 = var1.y() - var0.y();
        return var3 > 0.1 && var1.y() > 0.08 || !var2 && var3 < -0.1 && var1.y() < -0.08;
    }

    static boolean pullInputFresh(int var0, int var1) {
        int var2 = var0 - var1;
        return var2 >= 0 && var2 <= 5;
    }

    static boolean retainLandingProtection(int var0, boolean var1, boolean var2, boolean var3) {
        return !var3 && (!var2 || !var1 && var0 < 8);
    }

    static DevPhysics.Vec flightMomentum(boolean var0, DevPhysics.Vec var1, DevPhysics.Vec var2) {
        return var0 ? ZERO : var1.add(var2.cap(1.4)).cap(2.8);
    }

    static DevPhysics.Vec jump(DevPhysics.Vec var0, DevPhysics.Vec var1, double var2) {
        return jump(var0, var1, var2, ZERO);
    }

    static DevPhysics.Vec jump(DevPhysics.Vec var0, DevPhysics.Vec var1, double var2, DevPhysics.Vec var4) {
        if (var0.len() < 1.0E-6) {
            var0 = var4.len() > 1.0E-6 ? var4 : UP;
        }

        DevPhysics.Vec var5 = var0.unit();
        double var6 = clamp(var4.len(), 0.0, 2.8);
        double var8 = (1.65 + 1.15 * var6) * clamp(1.0 - var2 / 8.0, 0.28, 1.0);
        double var10 = 2.6 + 1.1999999999999997 * (var6 / 2.8);
        if (var5.y() < 0.0) {
            DevPhysics.Vec var16 = var1.mul(0.45).add(var5.mul(var8));
            double var13 = 0.42 * Math.min(1.0, -var5.y() / 0.32);
            return new DevPhysics.Vec(var16.x(), Math.min(-var13, var16.y()), var16.z()).cap(var10);
        } else {
            var5 = new DevPhysics.Vec(var5.x(), Math.max(0.32, var5.y()), var5.z()).unit();
            DevPhysics.Vec var12 = var1.mul(0.45).add(var5.mul(var8));
            return new DevPhysics.Vec(var12.x(), Math.max(0.42, var12.y()), var12.z()).cap(var10);
        }
    }

    record Vec(double x, double y, double z) {
        DevPhysics.Vec add(DevPhysics.Vec var1) {
            return new DevPhysics.Vec(this.x + var1.x, this.y + var1.y, this.z + var1.z);
        }

        DevPhysics.Vec sub(DevPhysics.Vec var1) {
            return new DevPhysics.Vec(this.x - var1.x, this.y - var1.y, this.z - var1.z);
        }

        DevPhysics.Vec mul(double var1) {
            return new DevPhysics.Vec(this.x * var1, this.y * var1, this.z * var1);
        }

        double dot(DevPhysics.Vec var1) {
            return this.x * var1.x + this.y * var1.y + this.z * var1.z;
        }

        DevPhysics.Vec cross(DevPhysics.Vec var1) {
            return new DevPhysics.Vec(
                this.y * var1.z - this.z * var1.y, this.z * var1.x - this.x * var1.z, this.x * var1.y - this.y * var1.x
            );
        }

        double len() {
            return Math.sqrt(this.dot(this));
        }

        DevPhysics.Vec unit() {
            double var1 = this.len();
            return var1 < 1.0E-9 ? new DevPhysics.Vec(0.0, 0.0, 0.0) : this.mul(1.0 / var1);
        }

        DevPhysics.Vec cap(double var1) {
            return this.len() > var1 ? this.unit().mul(var1) : this;
        }
    }
}
