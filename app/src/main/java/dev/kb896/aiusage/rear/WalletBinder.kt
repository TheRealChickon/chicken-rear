package dev.kb896.aiusage.rear

import android.content.AttributionSource
import android.content.ComponentName
import android.content.Intent
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.InputDevice
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Cached system interfaces used only by the Shizuku user service on this Xiaomi. */
internal class WalletBinder {
    private class Service(val type: Class<*>, val remote: Any) {
        constructor(key: String, name: String) : this(Class.forName(name), connect(key, name))
        fun method(name: String, n: Int) = type.methods.first { it.name == name && it.parameterCount == n }
        companion object {
            private fun connect(key: String, name: String): Any {
                val binder = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
                    .invoke(null, key) as IBinder
                return Class.forName(name + "\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, binder)!!
            }
        }
    }

    private val am = Service("activity", "android.app.IActivityManager")
    private val user = am.method("getCurrentUserId", 0)
    private val launch = am.method("startActivityAsUser", 11)
    private val power = Service("power", "android.os.IPowerManager")
    private val wake = power.method("wakeUp", 4)
    private val roles = Service("role", "android.app.role.IRoleManager")
    private val holders = roles.method("getRoleHoldersAsUser", 2)
    private val grant = roles.method("addRoleHolderAsUser", 5)
    private val listener = Class.forName("android.os.RemoteCallback\$OnResultListener")
    private val callback = Class.forName("android.os.RemoteCallback").getConstructor(listener)
    private val nfc = Service("nfc", "android.nfc.INfcAdapter")
    private val card = Service(Class.forName("android.nfc.INfcCardEmulation"),
        nfc.method("getNfcCardEmulationInterface", 0).invoke(nfc.remote)!!)
    private val preferred = card.method("getPreferredPaymentService", 1)
    private val component = preferred.returnType.getMethod("getComponent")
    private val source = AttributionSource.Builder(android.os.Process.myUid()).setPackageName(SHELL).build()
    private val token = Binder()
    private val settings = am.method("getContentProviderExternal", 4)
        .invoke(am.remote, "settings", 0, token, "rear-wallet").let { it.javaClass.getField("provider").get(it) }
    private val call = Class.forName("android.content.IContentProvider").getMethod("call",
        AttributionSource::class.java, String::class.java, String::class.java, String::class.java, Bundle::class.java)

    private fun read(table: String, key: String) =
        (call.invoke(settings, source, "settings", "GET_$table", key, Bundle().apply { putInt("_user", 0) }) as? Bundle)
            ?.getString("value")
    private fun holder() = (holders.invoke(roles.remote, ROLE, 0) as List<*>).singleOrNull()
    private fun preferredService() = preferred.invoke(card.remote, 0)?.let { component.invoke(it) as ComponentName }
    fun eligible() = user.invoke(am.remote) == 0 && when (read("system", "double_click_power_key")) {
        "chicken_rear_wallet", "chicken_rear_wallet_none" -> true
        else -> false
    } && holder() == GOOGLE
    fun warm() {
        check(read("system", "double_click_power_key") != null)
        holder()
        preferredService()
    }

    private fun switchTo(pkg: String): Boolean {
        val done = CountDownLatch(1)
        var ok = false
        val proxy = Proxy.newProxyInstance(listener.classLoader, arrayOf(listener)) { _, method, args ->
            if (method.name == "onResult") {
                ok = args?.firstOrNull() != null
                done.countDown()
            }
            null
        }
        grant.invoke(roles.remote, ROLE, pkg, 1, 0, callback.newInstance(proxy))
        return done.await(1200, TimeUnit.MILLISECONDS) && ok
    }

    fun wakeScreen() {
        runCatching { wake.invoke(power.remote, SystemClock.uptimeMillis(), 1, "rear:wallet", SHELL) }
    }

    fun open(start: Long, allowed: () -> Boolean): Boolean {
        if (!switchTo(MI)) return false
        val switched = SystemClock.elapsedRealtime()
        var secureAt = 0L
        var routeAt = 0L
        while (SystemClock.elapsedRealtime() - switched < 900) {
            if (!allowed()) return false
            val secure = read("secure", "nfc_payment_default_component") == ESE
            if (secure && secureAt == 0L) secureAt = SystemClock.elapsedRealtime() - start
            val routed = preferredService() == TARGET
            if (routed && routeAt == 0L) routeAt = SystemClock.elapsedRealtime() - start
            if (secure && routed && holder() == MI) {
                val ready = SystemClock.elapsedRealtime()
                val intent = Intent("com.miui.intent.action.DOUBLE_CLICK")
                    .setClassName("com.miui.tsmclient", "com.miui.tsmclient.ui.quick.DoubleClickActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val result = launch.invoke(am.remote, null, SHELL, intent, null, null, null, 0, 0, null, null, 0) as Int
                Log.i("RearGymWallet", "Role ${switched-start} ms, setting $secureAt ms, route $routeAt ms, NFC ${ready-start} ms, launch ${SystemClock.elapsedRealtime()-start} ms, result $result")
                return result >= 0
            }
            SystemClock.sleep(5)
        }
        return false
    }

    fun restore(): Boolean {
        if (holder() == MI) check(switchTo(GOOGLE))
        return holder() == GOOGLE
    }

    companion object {
        // Bind both events to Mi Wallet's UID on the main display. Never
        // fall back to a global Back if focus changes during dismissal.
        fun dismissPicker(): Boolean {
            val packages = Service("package", "android.content.pm.IPackageManager")
            val uid = packages.method("getPackageUid", 3)
                .invoke(packages.remote, "com.miui.tsmclient", 0L, 0) as Int
            if (uid < 0) return false
            val input = Service("input", "android.hardware.input.IInputManager")
            val send = input.method("injectInputEventToTarget", 3)
            val setDisplay = KeyEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
            if (RearTop.pick(RearTop.ask(0).orEmpty()) != WalletWindow.PICKER) return false
            val down = SystemClock.uptimeMillis()
            fun key(action: Int): Boolean {
                val event = KeyEvent(down, SystemClock.uptimeMillis(), action, KeyEvent.KEYCODE_BACK,
                    0, 0, -1, 0, KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_KEYBOARD)
                setDisplay.invoke(event, 0)
                return send.invoke(input.remote, event, 1, uid) == true
            }
            return key(KeyEvent.ACTION_DOWN) && key(KeyEvent.ACTION_UP)
        }

        private const val ROLE = "android.app.role.WALLET"
        private const val GOOGLE = "com.google.android.gms"
        private const val SHELL = "com.android.shell"
        private const val MI = "com.android.nfc"
        private const val ESE = "com.android.nfc/com.android.nfc.cardemulation.ESEWalletDummyService"
        private val TARGET = ComponentName.unflattenFromString(ESE)!!
    }
}
