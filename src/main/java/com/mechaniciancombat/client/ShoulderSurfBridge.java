package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/** Optional ShoulderSurfing handoff through reflection (no hard dependency). */
public final class ShoulderSurfBridge {
	private static final String API = "com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing";
	private static final String PERSPECTIVE_NEW =
			"com.github.exopandora.shouldersurfing.api.model.Perspective";
	private static final String PERSPECTIVE_LEGACY =
			"com.github.exopandora.shouldersurfing.api.client.Perspective";
	private static Object previous;

	private ShoulderSurfBridge() {
	}

	public static void registerHipFireCoupling() {
		try {
			Class<?> registrarType = Class.forName(
					"com.github.exopandora.shouldersurfing.plugin.ShoulderSurfingRegistrar");
			Object registrar = registrarType.getMethod("getInstance").invoke(null);
			Field callbacksField = registrarType.getDeclaredField(
					"cameraCouplingCallbacks");
			callbacksField.setAccessible(true);
			@SuppressWarnings("unchecked")
			List<Object> callbacks = (List<Object>) callbacksField.get(registrar);
			Class<?> callbackType = Class.forName(
					"com.github.exopandora.shouldersurfing.api.callback.ICameraCouplingCallback");
			callbacks.add(Proxy.newProxyInstance(
					ShoulderSurfBridge.class.getClassLoader(),
					new Class<?>[]{callbackType},
					(proxy, method, args) -> {
						if (method.getName().equals("isForcingCameraCoupling")
								&& args != null && args.length == 1
								&& args[0] instanceof Minecraft client) {
							return ShoulderCouplingState.shouldCoupleCamera(client);
						}
						return defaultValue(method.getReturnType());
					}));

			Field playerStatesField = registrarType.getDeclaredField(
					"playerStateCallbacks");
			playerStatesField.setAccessible(true);
			@SuppressWarnings("unchecked")
			List<Object> playerStates =
					(List<Object>) playerStatesField.get(registrar);
			Class<?> stateCallbackType = Class.forName(
					"com.github.exopandora.shouldersurfing.api.callback.IPlayerStateCallback");
			Class<?> resultType = Class.forName(
					"com.github.exopandora.shouldersurfing.api.callback.IPlayerStateCallback$Result");
			Object resultFalse = resultType.getField("FALSE").get(null);
			Object resultPass = resultType.getField("PASS").get(null);
			Object callback = Proxy.newProxyInstance(
					ShoulderSurfBridge.class.getClassLoader(),
					new Class<?>[]{stateCallbackType},
					(proxy, method, args) -> {
						if (method.getName().equals("isUsingItem")
								&& args != null && args.length == 1) {
							Object context = args[0];
							Object client = context.getClass().getMethod(
									"minecraft").invoke(context);
							Object cameraEntity = context.getClass().getMethod(
									"cameraEntity").invoke(context);
							if (client instanceof Minecraft mc
									&& mc.player == cameraEntity
									&& mc.player != null && mc.player.isUsingItem()
									&& ShoulderCouplingState
											.requiresDecoupledView(mc)) {
								return resultFalse;
							}
							return resultPass;
						}
						return defaultValue(method.getReturnType());
					});
			playerStates.add(0, callback);
			ShoulderCouplingState.markRegistered();
			TkGun.LOGGER.info(
					"[mechaniciancombat] ShoulderSurfing：腰射/瞄准相机耦合回调已注册");
		} catch (Throwable throwable) {
			if (modernEventHooksPresent()) {
				ShoulderCouplingState.markRegistered();
				TkGun.LOGGER.info(
						"[mechaniciancombat] ShoulderSurfing 5.x：相机耦合/使用物品事件钩子已接管");
			} else {
				TkGun.LOGGER.warn(
						"[mechaniciancombat] ShoulderSurfing 腰射耦合回调注册失败，改用 GunCamera 直接跟随：{}",
						throwable.toString());
			}
		}
	}

	private static boolean modernEventHooksPresent() {
		try {
			Class.forName(
					"com.github.exopandora.shouldersurfing.client.EventHooks");
			return true;
		} catch (ClassNotFoundException | LinkageError ignored) {
			return false;
		}
	}

	public static boolean goOverShoulder() {
		try {
			Object api = api();
			if (api == null) {
				return false;
			}
			Object current = currentPerspective();
			if (!isPerspective(current, "SHOULDER_SURFING")) {
				previous = current;
				changePerspective(api, perspective("SHOULDER_SURFING"));
			}
			return true;
		} catch (Throwable ignored) {
			return false;
		}
	}

	public static boolean skipFirstPersonToOverShoulder() {
		try {
			Object api = api();
			if (api == null) {
				return false;
			}
			changePerspective(api, perspective("SHOULDER_SURFING"));
			return true;
		} catch (Throwable ignored) {
			return false;
		}
	}

	public static boolean leaveOverShoulder() {
		try {
			Object api = api();
			if (api != null && previous != null
					&& !currentPerspective().equals(previous)) {
				changePerspective(api, previous);
			}
			previous = null;
			return api != null;
		} catch (Throwable ignored) {
			previous = null;
			return false;
		}
	}

	public static boolean isOverShoulderActive() {
		try {
			return api() != null
					&& isPerspective(currentPerspective(), "SHOULDER_SURFING");
		} catch (Throwable ignored) {
			return false;
		}
	}

	public static Float shoulderCameraYaw() {
		try {
			Object api = api();
			if (api != null && Boolean.TRUE.equals(
					invoke(api, "isShoulderSurfing"))) {
				Object camera = invoke(api, "getCamera");
				Object yaw = camera == null ? null
						: invoke(camera, "getYRot");
				return yaw instanceof Number number ? number.floatValue() : null;
			}
		} catch (Throwable ignored) {
		}
		return null;
	}

	public static String describe() {
		try {
			Object api = api();
			if (api == null) {
				return "无";
			}
			return currentPerspective() + "/解耦="
					+ invoke(api, "isCameraDecoupled")
					+ "/自由看=" + invoke(api, "isFreeLooking")
					+ "/越肩=" + invoke(api, "isShoulderSurfing");
		} catch (Throwable throwable) {
			return "不可用";
		}
	}

	private static Object api() throws ReflectiveOperationException {
		try {
			Class<?> type = Class.forName(API);
			Method method = type.getMethod("getInstance");
			return method.invoke(null);
		} catch (ClassNotFoundException | NoSuchMethodException ignored) {
			return null;
		}
	}

	private static Class<?> perspectiveClass() throws ClassNotFoundException {
		try {
			return Class.forName(PERSPECTIVE_NEW);
		} catch (ClassNotFoundException ignored) {
			return Class.forName(PERSPECTIVE_LEGACY);
		}
	}

	private static Object currentPerspective() throws ReflectiveOperationException {
		return perspectiveClass().getMethod("current").invoke(null);
	}

	private static Object perspective(String name)
			throws ReflectiveOperationException {
		Class<?> type = perspectiveClass();
		return type.getMethod("valueOf", String.class).invoke(null, name);
	}

	private static boolean isPerspective(Object perspective, String name) {
		return perspective instanceof Enum<?> value
				&& value.name().equals(name);
	}

	private static void changePerspective(Object api, Object perspective)
			throws ReflectiveOperationException {
		matchPerspectiveApi(api, perspective);
	}

	private static Object matchPerspectiveApi(Object api, Object perspective)
			throws ReflectiveOperationException {
		Method target = null;
		for (Method method : api.getClass().getMethods()) {
			if (method.getName().equals("changePerspective")
					&& method.getParameterCount() == 1) {
				target = method;
				break;
			}
		}
		if (target == null) {
			throw new NoSuchMethodException("changePerspective");
		}
		Class<?> expected = target.getParameterTypes()[0];
		Object value = perspective;
		if (!expected.isInstance(value)) {
			try {
				value = perspective.getClass()
						.getMethod("toNewApi").invoke(perspective);
			} catch (ReflectiveOperationException ignored) {
				value = expected.getMethod("valueOf", String.class).invoke(
						null, ((Enum<?>) perspective).name());
			}
		}
		return target.invoke(api, value);
	}

	private static Object invoke(Object target, String name)
			throws ReflectiveOperationException {
		return target.getClass().getMethod(name).invoke(target);
	}

	private static Object defaultValue(Class<?> type) {
		if (!type.isPrimitive()) {
			return null;
		}
		if (type == boolean.class) {
			return false;
		}
		if (type == char.class) {
			return '\0';
		}
		if (type == float.class) {
			return 0.0F;
		}
		if (type == double.class) {
			return 0.0D;
		}
		if (type == long.class) {
			return 0L;
		}
		return 0;
	}
}
