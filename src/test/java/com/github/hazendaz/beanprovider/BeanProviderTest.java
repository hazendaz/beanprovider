/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright 2011-2026 Hazendaz
 */
package com.github.hazendaz.beanprovider;

import jakarta.annotation.Resource;
import jakarta.inject.Inject;
import jakarta.xml.ws.WebServiceContext;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.junit.jupiter.EnableWeld;
import org.jboss.weld.junit.jupiter.WeldInitiator;
import org.jboss.weld.junit.jupiter.WeldSetup;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * The Class BeanProviderTest.
 */
@EnableWeld
class BeanProviderTest {

    /** The context. */
    @Resource
    private WebServiceContext context;

    /** The weld. */
    @WeldSetup
    public WeldInitiator weld = WeldInitiator.of(new Weld());

    /** The dummy injection. */
    @PostInject
    private DummyInjection dummyInjection;

    /**
     * Instantiates a new bean provider test.
     */
    BeanProviderTest() {
    }

    /**
     * Inject fields empty map.
     */
    @Test
    void injectFields_empty_map() {
        final Map<String, Class<? extends Annotation>> ignoreMap = new ConcurrentHashMap<>();
        Assertions.assertSame(this, BeanProvider.injectFields(this, ignoreMap));
    }

    /**
     * Inject fields full map.
     */
    @Test
    void injectFields_full_map() {
        final Map<String, Class<? extends Annotation>> ignoreMap = new ConcurrentHashMap<>();
        ignoreMap.put("context", Resource.class);
        Assertions.assertSame(this, BeanProvider.injectFields(this, ignoreMap));
    }

    /**
     * Inject fields missing property.
     */
    @Test
    void injectFields_missing_property() {
        final Map<String, Class<? extends Annotation>> ignoreMap = new ConcurrentHashMap<>();
        ignoreMap.put("inject", Inject.class);
        Assertions.assertThrows(IllegalArgumentException.class, () -> BeanProvider.injectFields(this, ignoreMap));
    }

    /**
     * Inject fields null instance.
     */
    @Test
    void injectFields_null_instance() {
        final Map<String, Class<? extends Annotation>> ignoreMap = new ConcurrentHashMap<>();
        Assertions.assertThrows(IllegalArgumentException.class, () -> BeanProvider.injectFields(null, ignoreMap));
    }

    /**
     * Inject fields null map.
     */
    @Test
    void injectFields_null_map() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> BeanProvider.injectFields(this, null));
    }

    /**
     * Inject fields null map key.
     */
    @Test
    void injectFields_null_map_key() {
        final Map<String, Class<? extends Annotation>> ignoreMap = new HashMap<>();
        ignoreMap.put(null, Inject.class);
        Assertions.assertThrows(IllegalArgumentException.class, () -> BeanProvider.injectFields(this, ignoreMap));
    }

    /**
     * Inject fields null map property.
     */
    @Test
    void injectFields_null_map_property() {
        final Map<String, Class<? extends Annotation>> ignoreMap = new HashMap<>();
        ignoreMap.put("inject", null);
        Assertions.assertThrows(IllegalArgumentException.class, () -> BeanProvider.injectFields(this, ignoreMap));
    }

    /**
     * Inject fields successful injection.
     */
    @Test
    void injectFields_successful_injection() {
        Assertions.assertNull(this.dummyInjection);
        final Map<String, Class<? extends Annotation>> ignoreMap = new ConcurrentHashMap<>();
        Assertions.assertSame(this, BeanProvider.injectFields(this, ignoreMap));
        Assertions.assertEquals("DummyInjection", this.dummyInjection.getName());
    }

    /**
     * Private constructor test.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void privateConstructorTest() throws Exception {
        final Constructor<?>[] constructors = BeanProvider.class.getDeclaredConstructors();
        constructors[0].setAccessible(true);
        constructors[0].newInstance((Object[]) null);
        for (final Constructor<?> constructor : constructors) {
            Assertions.assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        }
    }

}
