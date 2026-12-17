package diable.scripts.util

import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType


object ReflectionUtils {

    private val GET_FIELD: MethodHandle
    private val SET_FIELD: MethodHandle
    private val GET_FIELD_TYPE: MethodHandle
    private val GET_FIELD_NAME: MethodHandle
    private val SET_FIELD_ACCESSIBLE: MethodHandle

    private val INVOKE_METHOD: MethodHandle
    private val GET_METHOD_NAME: MethodHandle
    private val GET_METHOD_RETURN: MethodHandle
    private val GET_METHOD_PARAMS: MethodHandle
    private val SET_METHOD_ACCESSIBLE: MethodHandle

    private val NEW_INSTANCE: MethodHandle
    private val GET_CONSTRUCTOR_PARAMS: MethodHandle
    private val SET_CONSTRUCTOR_ACCESSIBLE: MethodHandle

    private val OBJECT_CLASS: Class<*> = Any::class.java
    private val OBJECT_ARRAY_CLASS: Class<*> = Array<Any>::class.java
    private val CLASS_CLASS: Class<*> = Class::class.java
    private val CLASS_ARRAY_CLASS: Class<*> = arrayOfNulls<Class<*>>(0).javaClass
    private val STRING_CLASS: Class<*> = String::class.java
    private val BOOLEAN_PRIMITIVE: Class<*> = Boolean::class.javaPrimitiveType!!
    private val VOID_PRIMITIVE: Class<*> = Void.TYPE

    init {
        try {
            val bootstrap: ClassLoader? = Class::class.java.classLoader

            val fieldClass = Class.forName("java.lang.reflect.Field", false, bootstrap)
            GET_FIELD = handle(fieldClass, "get", OBJECT_CLASS, OBJECT_CLASS)
            SET_FIELD = handle(fieldClass, "set", VOID_PRIMITIVE, OBJECT_CLASS, OBJECT_CLASS)
            GET_FIELD_TYPE = handle(fieldClass, "getType", CLASS_CLASS)
            GET_FIELD_NAME = handle(fieldClass, "getName", STRING_CLASS)
            SET_FIELD_ACCESSIBLE = handle(fieldClass, "setAccessible", VOID_PRIMITIVE, BOOLEAN_PRIMITIVE)

            val methodClass = Class.forName("java.lang.reflect.Method", false, bootstrap)
            INVOKE_METHOD = handle(methodClass, "invoke", OBJECT_CLASS, OBJECT_CLASS, OBJECT_ARRAY_CLASS).asFixedArity()
            GET_METHOD_NAME = handle(methodClass, "getName", STRING_CLASS)
            GET_METHOD_RETURN = handle(methodClass, "getReturnType", CLASS_CLASS)
            GET_METHOD_PARAMS = handle(methodClass, "getParameterTypes", CLASS_ARRAY_CLASS)
            SET_METHOD_ACCESSIBLE = handle(methodClass, "setAccessible", VOID_PRIMITIVE, BOOLEAN_PRIMITIVE)

            val constructorClass = Class.forName("java.lang.reflect.Constructor", false, bootstrap)
            NEW_INSTANCE = handle(constructorClass, "newInstance", OBJECT_CLASS, OBJECT_ARRAY_CLASS).asFixedArity()
            GET_CONSTRUCTOR_PARAMS = handle(constructorClass, "getParameterTypes", CLASS_ARRAY_CLASS)
            SET_CONSTRUCTOR_ACCESSIBLE = handle(constructorClass, "setAccessible", VOID_PRIMITIVE, BOOLEAN_PRIMITIVE)
        } catch (t: Throwable) {
            throw RuntimeException("Could not bind method handles onto java.lang.reflect", t)
        }
    }

    private fun handle(owner: Class<*>, name: String, returnType: Class<*>, vararg paramTypes: Class<*>): MethodHandle {
        return MethodHandles.lookup().findVirtual(owner, name, MethodType.methodType(returnType, paramTypes.toList()))
    }

    private fun nameOf(field: Any): String {
        try {
            return GET_FIELD_NAME.invokeWithArguments(field) as String
        } catch (t: Throwable) {
            throw RuntimeException("Could not read a field's name", t)
        }
    }

    private fun typeOf(field: Any): Class<*> {
        try {
            return GET_FIELD_TYPE.invokeWithArguments(field) as Class<*>
        } catch (t: Throwable) {
            throw RuntimeException("Could not read a field's type", t)
        }
    }

    private fun methodNameOf(method: Any): String {
        try {
            return GET_METHOD_NAME.invokeWithArguments(method) as String
        } catch (t: Throwable) {
            throw RuntimeException("Could not read a method's name", t)
        }
    }

    private fun returnTypeOf(method: Any): Class<*> {
        try {
            return GET_METHOD_RETURN.invokeWithArguments(method) as Class<*>
        } catch (t: Throwable) {
            throw RuntimeException("Could not read a method's return type", t)
        }
    }

    private fun paramTypesOf(method: Any): Array<Class<*>> {
        try {
            @Suppress("UNCHECKED_CAST")
            return GET_METHOD_PARAMS.invokeWithArguments(method) as Array<Class<*>>
        } catch (t: Throwable) {
            throw RuntimeException("Could not read a method's parameter types", t)
        }
    }

    private fun constructorParamTypesOf(constructor: Any): Array<Class<*>> {
        try {
            @Suppress("UNCHECKED_CAST")
            return GET_CONSTRUCTOR_PARAMS.invokeWithArguments(constructor) as Array<Class<*>>
        } catch (t: Throwable) {
            throw RuntimeException("Could not read a constructor's parameter types", t)
        }
    }
    fun getMethodMatching(name: String,method:Any): ReflectedMethod{
        return ReflectedMethod(method)
    }
    @JvmStatic
    fun get(instance: Any, name: String?, assignableTo: Class<*>? = null, searchSuperclass: Boolean = false): Any? {
        val clazz = instance.javaClass
        val matches = getFieldsMatching(clazz, name, null, assignableTo, null, searchSuperclass)
        if (matches.isEmpty()) {
            throw IllegalArgumentException("No field found for name: '" + orAny(name) + "' on class: " +
                    clazz.name + " that is assignable to type: '" + orAny(assignableTo) + "'.")
        }
        if (matches.size > 1) {
            throw IllegalArgumentException("Ambiguous fields with name: '" + orAny(name) + "' on class: " +
                    clazz.name + " assignable to type: '" + orAny(assignableTo) + "'. Multiple fields match.")
        }
        return matches[0].get(instance)
    }

    @JvmStatic
    fun set(instance: Any, name: String?, value: Any?, searchSuperclass: Boolean = false) {
        val clazz = instance.javaClass
        val valueType: Class<*>? = value?.javaClass
        val matches = getFieldsMatching(clazz, name, null, null, valueType, searchSuperclass)
        if (matches.isEmpty()) {
            throw IllegalArgumentException("No field found for name: '" + orAny(name) + "' on class: " +
                    clazz.name + " that accepts type: '" + orNull(valueType) + "'.")
        }
        if (matches.size > 1) {
            throw IllegalArgumentException("Ambiguous fields with name: '" + orAny(name) + "' on class: " +
                    clazz.name + " accepting type: '" + orNull(valueType) + "'. Multiple fields match.")
        }
        matches[0].set(instance, value)
    }


    @Suppress("duplicatedCode")
    @JvmStatic
    fun invoke(instance: Any, name: String, vararg args: Any?): Any? {
        val clazz = instance.javaClass
        val paramTypes = typesOf(args)
        val matches = getMethodsMatching(clazz, name, null, null, paramTypes)
        if (matches.isEmpty()) {
            throw IllegalArgumentException("No method found for name: '" + name + "' on class: " + clazz.name +
                    " with compatible parameter types derived from arguments: " + describe(paramTypes))
        }
        if (matches.size > 1) {
            throw IllegalArgumentException("Ambiguous method call for name: '" + name + "' on class: " +
                    clazz.name + ". Multiple methods match parameter types derived from arguments: " +
                    describe(paramTypes))
        }
        return matches[0].invoke(instance, *args)
    }

    @Suppress("duplicatedCode")
    fun invokeStatic(clazz: Class<*>, name: String, vararg args: Any?): Any? {
        val paramTypes = typesOf(args)
        val matches = getMethodsMatching(clazz, name, null, null, paramTypes)
        if (matches.isEmpty()) {
            throw IllegalArgumentException("No method found for name: '" + name + "' on class: " + clazz.name +
                    " with compatible parameter types derived from arguments: " + describe(paramTypes))
        }
        if (matches.size > 1) {
            throw IllegalArgumentException("Ambiguous method call for name: '" + name + "' on class: " +
                    clazz.name + ". Multiple methods match parameter types derived from arguments: " +
                    describe(paramTypes))
        }
        return matches[0].invoke(null, *args)
    }

    fun hasMethodOfName(instance: Any, name: String): Boolean {
        return getMethodsMatching(instance.javaClass, name, null, null, null).isNotEmpty()
    }

    fun hasFieldOfName(instance: Any, name: String): Boolean {
        return getFieldsMatching(instance.javaClass, name, null, null, null, true).isNotEmpty()
    }

    fun hasFieldOfType(instance: Any, type: Class<*>): Boolean {
        return getFieldsMatching(instance.javaClass, null, null, type, null, true).isNotEmpty()
    }

    fun invokeIfExists(instance: Any, name: String, vararg args: Any?): Any? {
        val matches = getMethodsMatching(instance.javaClass, name, null, null, typesOf(args))
        if (matches.size != 1) return null
        return matches[0].invoke(instance, *args)
    }
    fun findMethod(
        clazz: Class<*>,
        name: String,
        returnType: Class<*>,
        vararg parameterTypes: Class<*>
    ): ReflectedMethod? {
        val matches = getMethodsMatching(
            clazz,
            name,
            null,
            parameterTypes.size,
            null
        ).filter {
            it.returnType == returnType &&
                    it.parameterTypes.contentEquals(parameterTypes)
        }

        require(matches.size <= 1) {
            "Ambiguous method '$name' on ${clazz.name}"
        }

        return matches.firstOrNull()
    }

    fun findMethod(
        instance: Any,
        name: String,
        returnType: Class<*>,
        vararg parameterTypes: Class<*>
    ): ReflectedMethod? =
        findMethod(instance.javaClass, name, returnType, *parameterTypes)

    fun getFieldsMatching(clazz: Class<*>, name: String?, exactType: Class<*>?, assignableTo: Class<*>?,
                          accepts: Class<*>?, searchSuperclass: Boolean): List<ReflectedField> {
        val matches = ArrayList<ReflectedField>()
        for (field in collectFields(clazz, searchSuperclass)) {
            if (name != null && name != nameOf(field)) continue

            if (exactType != null || accepts != null || assignableTo != null) {
                val fieldType = typeOf(field)

                if (exactType != null && exactType != fieldType) continue
                if (accepts != null && !isParameterCompatible(fieldType, accepts)) continue
                if (assignableTo != null && !assignableTo.isAssignableFrom(fieldType)) continue

                if (fieldType == OBJECT_CLASS &&
                    name == null &&
                    exactType != OBJECT_CLASS &&
                    assignableTo != OBJECT_CLASS &&
                    accepts != OBJECT_CLASS) {
                    continue
                }
            }
            matches.add(ReflectedField(field))
        }
        return matches
    }


    fun getFieldsMatching(instance: Any, name: String?, exactType: Class<*>?, assignableTo: Class<*>?,
                          accepts: Class<*>?, searchSuperclass: Boolean): List<ReflectedField> {
        return getFieldsMatching(instance.javaClass, name, exactType, assignableTo, accepts, searchSuperclass)
    }


    fun getMethodsMatching(clazz: Class<*>, name: String?, returnTypeAssignableTo: Class<*>?,
                           numOfParams: Int?, parameterTypes: Array<out Class<*>?>?): List<ReflectedMethod> {
        val matches = ArrayList<ReflectedMethod>()
        for (method in collectMethods(clazz)) {
            if (name != null && name != methodNameOf(method)) continue

            if (returnTypeAssignableTo != null && !returnTypeAssignableTo.isAssignableFrom(returnTypeOf(method))) {
                continue
            }

            if (numOfParams != null || parameterTypes != null) {
                val actual = paramTypesOf(method)

                if (numOfParams != null && numOfParams != actual.size) continue
                if (parameterTypes != null && !parametersCompatible(actual, parameterTypes)) continue
            }
            matches.add(ReflectedMethod(method))
        }
        return matches
    }


    fun getMethodsMatching(instance: Any, name: String?, returnTypeAssignableTo: Class<*>?,
                           numOfParams: Int?, parameterTypes: Array<out Class<*>?>?): List<ReflectedMethod> {
        return getMethodsMatching(instance.javaClass, name, returnTypeAssignableTo, numOfParams, parameterTypes)
    }


    fun getConstructorsMatching(clazz: Class<*>, numOfParams: Int?,
                                parameterTypes: Array<out Class<*>?>?): List<ReflectedConstructor> {
        val matches = ArrayList<ReflectedConstructor>()
        val constructors: Array<out Any> = clazz.declaredConstructors
        for (constructor in constructors) {
            val actual = constructorParamTypesOf(constructor)

            if (numOfParams != null && numOfParams != actual.size) continue
            if (parameterTypes != null && !parametersCompatible(actual, parameterTypes)) continue

            matches.add(ReflectedConstructor(constructor))
        }
        return matches
    }

    private fun parametersCompatible(actual: Array<Class<*>>, requested: Array<out Class<*>?>): Boolean {
        if (requested.size != actual.size) return false
        for (i in requested.indices) {
            if (!isParameterCompatible(actual[i], requested[i])) return false
        }
        return true
    }

    private fun collectFields(clazz: Class<*>, searchSuperclass: Boolean): Set<Any> {
        val fields = LinkedHashSet<Any>()
        if (!searchSuperclass) {
            val declared: Array<out Any> = clazz.declaredFields
            for (field in declared) fields.add(field)
            return fields
        }
        // Stops at Object, whose own fields belong to nobody's search.
        var current: Class<*>? = clazz
        while (current != null && current != OBJECT_CLASS) {
            val declared: Array<out Any> = current.declaredFields
            for (field in declared) fields.add(field)
            current = current.superclass
        }
        return fields
    }

    private fun collectMethods(clazz: Class<*>): Set<Any> {
        val methods = LinkedHashSet<Any>()
        val declared: Array<out Any> = clazz.declaredMethods
        val inherited: Array<out Any> = clazz.methods
        for (method in declared) methods.add(method)
        for (method in inherited) methods.add(method)
        return methods
    }


    private val PRIMITIVE_TO_WRAPPER = HashMap<Class<*>, Class<*>>()


    private val WRAPPER_TO_PRIMITIVE = HashMap<Class<*>, Class<*>>()


    private val PRIMITIVE_WIDENS_FROM = HashMap<Class<*>, Set<Class<*>>>()

    init {
        val booleanType = Boolean::class.javaPrimitiveType!!
        val byteType = Byte::class.javaPrimitiveType!!
        val charType = Char::class.javaPrimitiveType!!
        val shortType = Short::class.javaPrimitiveType!!
        val intType = Int::class.javaPrimitiveType!!
        val longType = Long::class.javaPrimitiveType!!
        val floatType = Float::class.javaPrimitiveType!!
        val doubleType = Double::class.javaPrimitiveType!!

        PRIMITIVE_TO_WRAPPER[booleanType] = Boolean::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[byteType] = Byte::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[charType] = Char::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[shortType] = Short::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[intType] = Int::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[longType] = Long::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[floatType] = Float::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[doubleType] = Double::class.javaObjectType
        PRIMITIVE_TO_WRAPPER[Void.TYPE] = Void::class.java

        for (entry in PRIMITIVE_TO_WRAPPER.entries) {
            WRAPPER_TO_PRIMITIVE[entry.value] = entry.key
        }

        PRIMITIVE_WIDENS_FROM[shortType] = setOf(byteType)
        PRIMITIVE_WIDENS_FROM[intType] = setOf(byteType, shortType, charType)
        PRIMITIVE_WIDENS_FROM[longType] = setOf(byteType, shortType, charType, intType)
        PRIMITIVE_WIDENS_FROM[floatType] = setOf(byteType, shortType, charType, intType, longType)
        PRIMITIVE_WIDENS_FROM[doubleType] = setOf(byteType, shortType, charType, intType, longType, floatType)
    }

    private fun isParameterCompatible(targetType: Class<*>, callerArgType: Class<*>?): Boolean {
        if (callerArgType == null) return !targetType.isPrimitive
        if (targetType == callerArgType) return true

        val targetPrimitive = targetType.isPrimitive
        val callerPrimitive = callerArgType.isPrimitive

        if (!callerPrimitive && !targetPrimitive) {
            return targetType.isAssignableFrom(callerArgType)
        }


        if (callerPrimitive && targetPrimitive) {
            val widens = PRIMITIVE_WIDENS_FROM[targetType]
            return widens != null && widens.contains(callerArgType)
        }


        if (callerPrimitive) {
            val boxed = PRIMITIVE_TO_WRAPPER[callerArgType]
            return boxed != null && targetType.isAssignableFrom(boxed)
        }

        val unboxed = WRAPPER_TO_PRIMITIVE[callerArgType] ?: return false
        if (unboxed == targetType) return true
        val widens = PRIMITIVE_WIDENS_FROM[targetType]
        return widens != null && widens.contains(unboxed)
    }


    private fun typesOf(args: Array<out Any?>): Array<Class<*>?> {
        val types = arrayOfNulls<Class<*>>(args.size)
        for (i in args.indices) {
            types[i] = args[i]?.javaClass
        }
        return types
    }

    private fun orAny(name: String?): String = name ?: "<any>"

    private fun orAny(type: Class<*>?): String = type?.name ?: "<any>"

    private fun orNull(type: Class<*>?): String = type?.name ?: "null"

    private fun describe(types: Array<out Class<*>?>): String {
        val out = StringBuilder("[")
        for (i in types.indices) {
            if (i > 0) out.append(", ")
            out.append(types[i]?.name ?: "null")
        }
        return out.append(']').toString()
    }


    class ReflectedField internal constructor(private val field: Any) {
        val type: Class<*> = typeOf(field)

        val name: String = nameOf(field)

        fun get(instance: Any?): Any? {
            try {
                SET_FIELD_ACCESSIBLE.invokeWithArguments(field, true)
                return GET_FIELD.invokeWithArguments(field, instance)
            } catch (t: Throwable) {
                throw RuntimeException("Could not read field '$name'", t)
            }
        }


        fun set(instance: Any?, value: Any?) {
            try {
                SET_FIELD_ACCESSIBLE.invokeWithArguments(field, true)
                SET_FIELD.invokeWithArguments(field, instance, value)
            } catch (t: Throwable) {
                throw RuntimeException("Could not write field '$name'", t)
            }
        }
    }


    class ReflectedMethod internal constructor(private val method: Any) {

        val parameterTypes: Array<Class<*>> = paramTypesOf(method)

        val returnType: Class<*> = returnTypeOf(method)

        val name: String = methodNameOf(method)

        fun invoke(instance: Any?, vararg arguments: Any?): Any? {
            val args: Array<Any?> = arrayOf(*arguments)
            try {
                SET_METHOD_ACCESSIBLE.invokeWithArguments(method, true)
                return INVOKE_METHOD.invokeWithArguments(method, instance, args)
            } catch (t: Throwable) {
                throw RuntimeException("Could not invoke method '$name'", t)
            }
        }
    }


    class ReflectedConstructor internal constructor(private val constructor: Any) {

        val parameterTypes: Array<Class<*>> = constructorParamTypesOf(constructor)


        fun newInstance(vararg arguments: Any?): Any? {
            val args: Array<Any?> = arrayOf(*arguments)
            try {
                SET_CONSTRUCTOR_ACCESSIBLE.invokeWithArguments(constructor, true)
                return NEW_INSTANCE.invokeWithArguments(constructor, args)
            } catch (t: Throwable) {
                throw RuntimeException("Could not invoke constructor", t)
            }
        }
    }
}
