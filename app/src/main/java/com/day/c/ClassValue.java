package com.day.c;

import java.util.concurrent.ConcurrentHashMap;

/** ponytail: Android < 13 has no java.lang.ClassValue; lucene-core is rewritten onto this type */
public abstract class ClassValue<T> {
    private final ConcurrentHashMap<Class<?>, T> map = new ConcurrentHashMap<>();

    protected ClassValue() {}

    protected abstract T computeValue(Class<?> type);

    public T get(Class<?> type) {
        return map.computeIfAbsent(type, this::computeValue);
    }

    public void remove(Class<?> type) {
        map.remove(type);
    }
}
