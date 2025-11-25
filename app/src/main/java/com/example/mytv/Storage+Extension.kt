package com.example.mytv

import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

inline fun <reified T> SharedPreferences.sharedPref(
	defaultValue: T = defaultForType()
) = object : ReadWriteProperty<Any, T> {
	override fun getValue(thisRef: Any, property: KProperty<*>) =
		this@sharedPref[getKey(thisRef, property), defaultValue] ?: defaultValue

	override fun setValue(thisRef: Any, property: KProperty<*>, value: T) {
		this@sharedPref[getKey(thisRef, property)] = value
	}

	private fun getKey(thisRef: Any, property: KProperty<*>) =
		BuildConfig.APPLICATION_ID + property.name
}

inline fun <reified T> defaultForType(): T = when (T::class) {
	String::class -> "" as T
	Int::class -> 0 as T
	Boolean::class -> false as T
	Float::class -> 0F as T
	Long::class -> 0L as T
	else -> throw IllegalArgumentException("Default value not found for type ${T::class.simpleName}")
}

inline operator fun <reified T> SharedPreferences.get(
	key: String,
	defaultValue: T?
): T? {
	when (T::class) {
		Boolean::class -> return this.getBoolean(key, defaultValue as Boolean) as T
		Float::class -> return this.getFloat(key, defaultValue as Float) as T
		Double::class -> return java.lang.Double.longBitsToDouble(
			this.getLong(
				key, java.lang.Double.doubleToLongBits(defaultValue as Double)
			)
		) as T

		Int::class -> return this.getInt(key, defaultValue as Int) as T
		Long::class -> return this.getLong(key, defaultValue as Long) as T
		String::class -> return this.getString(key, defaultValue as String) as T
		else -> {
			if (defaultValue is Set<*>) {
				@Suppress("UNCHECKED_CAST")
				return this.getStringSet(key, defaultValue as Set<String>) as T
			}
		}
	}

	return defaultValue
}

inline operator fun <reified T> SharedPreferences.set(key: String, value: T?) {
	val editor = this.edit()

	when (T::class) {
		Boolean::class -> (value as? Boolean)?.let { editor.putBoolean(key, it) }
		Float::class -> (value as? Float)?.let { editor.putFloat(key, it) }
		Double::class -> (value as? Double)?.let {
			editor.putLong(
				key, java.lang.Double.doubleToLongBits(it)
			)
		}

		Int::class -> (value as? Int)?.let { editor.putInt(key, it) }
		Long::class -> (value as? Long)?.let { editor.putLong(key, it) }
		String::class -> (value as? String)?.let { editor.putString(key, it) }
		else -> {
			if (value is Set<*>) {
				@Suppress("UNCHECKED_CAST")
				(value as? Set<String>)?.let { editor.putStringSet(key, it) }
			}
		}
	}

	editor.apply()
}