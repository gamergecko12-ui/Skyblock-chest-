package dev.skyodyssey;

import java.util.Locale;

/**
 * Builds item_display "transformation" SNBT for rotating a model part around a pivot (hinge) and
 * rotating the whole thing by the chest facing. All coordinates are in blocks, relative to the block centre.
 */
public final class Pose {
	private Pose() {}

	public record Vec(double x, double y, double z) {
		Vec add(Vec o) { return new Vec(x + o.x, y + o.y, z + o.z); }
		Vec sub(Vec o) { return new Vec(x - o.x, y - o.y, z - o.z); }
	}

	/** Quaternion as {x,y,z,w}. Right-handed rotation about an axis ('x','y','z') in degrees. */
	public static double[] quat(char axis, double deg) {
		double h = Math.toRadians(deg) / 2.0;
		double s = Math.sin(h), c = Math.cos(h);
		return switch (axis) {
			case 'x' -> new double[]{s, 0, 0, c};
			case 'y' -> new double[]{0, s, 0, c};
			default -> new double[]{0, 0, s, c};
		};
	}

	/** Hamilton product a*b (apply b first, then a). */
	public static double[] mul(double[] a, double[] b) {
		double ax = a[0], ay = a[1], az = a[2], aw = a[3];
		double bx = b[0], by = b[1], bz = b[2], bw = b[3];
		return new double[]{
				aw * bx + ax * bw + ay * bz - az * by,
				aw * by - ax * bz + ay * bw + az * bx,
				aw * bz + ax * by - ay * bx + az * bw,
				aw * bw - ax * bx - ay * by - az * bz
		};
	}

	public static Vec rot(double[] q, Vec v) {
		double[] p = {v.x, v.y, v.z, 0};
		double[] qc = {-q[0], -q[1], -q[2], q[3]};
		double[] r = mul(mul(q, p), qc);
		return new Vec(r[0], r[1], r[2]);
	}

	/**
	 * @param facingYawDeg block-state y rotation of the chest (0 north, 90 east, 180 south, 270 west)
	 * @param axis         axis of the local rotation ('x' lid, 'y' shackle)
	 * @param angleDeg     local rotation angle
	 * @param hinge        pivot relative to block centre (blocks)
	 * @param lift         extra translation in the model's local (north-facing) space (blocks)
	 */
	public static String transformation(double facingYawDeg, char axis, double angleDeg, Vec hinge, Vec lift) {
		double[] qf = quat('y', -facingYawDeg);
		double[] ql = quat(axis, angleDeg);
		double[] q = mul(qf, ql);
		Vec local = hinge.sub(rot(ql, hinge)).add(lift);
		Vec t = rot(qf, local);
		double[] right = Config.displayModelFlip ? new double[]{0, 1, 0, 0} : new double[]{0, 0, 0, 1};
		return "{translation:[" + fl(t.x) + "," + fl(t.y) + "," + fl(t.z) + "],left_rotation:[" + fl(q[0]) + "," + fl(q[1]) + "," + fl(q[2]) + "," + fl(q[3])
				+ "],scale:[1f,1f,1f],right_rotation:[" + fl(right[0]) + "," + fl(right[1]) + "," + fl(right[2]) + "," + fl(right[3]) + "]}";
	}

	private static String fl(double d) {
		return String.format(Locale.ROOT, "%.5ff", d);
	}
}
