package dev.howluma.spreecore;

final class WindTntMath {
    static double clamp(double var0, double var2, double var4) {
        return Math.max(var2, Math.min(var0, var4));
    }

    static double config(double var0, double var2, double var4, double var6) {
        return Double.isFinite(var0) ? clamp(var0, var4, var6) : var2;
    }

    static double[] interval(WindTntMath.V var0, WindTntMath.V var1, WindTntMath.Box var2, double var3) {
        double[] var5 = new double[]{var0.x, var0.y, var0.z};
        double[] var6 = new double[]{var1.x, var1.y, var1.z};
        double[] var7 = new double[]{var2.min.x - var3, var2.min.y - var3, var2.min.z - var3};
        double[] var8 = new double[]{var2.max.x + var3, var2.max.y + var3, var2.max.z + var3};
        double var9 = 0.0;
        double var11 = 1.0;

        for (int var13 = 0; var13 < 3; var13++) {
            if (Math.abs(var6[var13]) < 1.0E-9) {
                if (var5[var13] < var7[var13] || var5[var13] > var8[var13]) {
                    return null;
                }
            } else {
                double var14 = (var7[var13] - var5[var13]) / var6[var13];
                double var16 = (var8[var13] - var5[var13]) / var6[var13];
                if (var14 > var16) {
                    double var18 = var14;
                    var14 = var16;
                    var16 = var18;
                }

                var9 = Math.max(var9, var14);
                var11 = Math.min(var11, var16);
                if (var9 > var11) {
                    return null;
                }
            }
        }

        return new double[]{var9, var11};
    }

    static double closest(WindTntMath.V var0, WindTntMath.V var1, WindTntMath.V var2, double[] var3) {
        double var4 = var1.dot(var1);
        return var4 < 1.0E-10 ? var3[0] : clamp(var2.minus(var0).dot(var1) / var4, var3[0], var3[1]);
    }

    static WindTntMath.V bonus(WindTntMath.V var0, WindTntMath.V var1, WindTntMath.V var2, double var3, double var5) {
        WindTntMath.V var7 = var0.minus(var1);
        double var8 = var7.len();
        if (Double.isFinite(var8) && !(var8 >= var3) && !(var3 <= 0.0) && !(var5 <= 0.0)) {
            WindTntMath.V var10 = var8 < 0.12 ? var2.unit() : var7.unit();
            return var10.times(var5 * (1.0 - var8 / var3));
        } else {
            return new WindTntMath.V(0.0, 0.0, 0.0);
        }
    }

    record Box(WindTntMath.V min, WindTntMath.V max) {
        WindTntMath.V center() {
            return this.min.plus(this.max).times(0.5);
        }
    }

    record V(double x, double y, double z) {
        WindTntMath.V plus(WindTntMath.V var1) {
            return new WindTntMath.V(this.x + var1.x, this.y + var1.y, this.z + var1.z);
        }

        WindTntMath.V minus(WindTntMath.V var1) {
            return new WindTntMath.V(this.x - var1.x, this.y - var1.y, this.z - var1.z);
        }

        WindTntMath.V times(double var1) {
            return new WindTntMath.V(this.x * var1, this.y * var1, this.z * var1);
        }

        double dot(WindTntMath.V var1) {
            return this.x * var1.x + this.y * var1.y + this.z * var1.z;
        }

        double len() {
            return Math.sqrt(this.dot(this));
        }

        boolean finite() {
            return Double.isFinite(this.x) && Double.isFinite(this.y) && Double.isFinite(this.z);
        }

        WindTntMath.V unit() {
            double var1 = this.len();
            return var1 > 1.0E-8 && Double.isFinite(var1) ? this.times(1.0 / var1) : new WindTntMath.V(0.0, 0.0, 0.0);
        }
    }
}
