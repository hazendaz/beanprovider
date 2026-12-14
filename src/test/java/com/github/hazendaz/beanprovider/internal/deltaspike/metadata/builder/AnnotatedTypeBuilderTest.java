/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright 2011-2026 Hazendaz
 */
/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.github.hazendaz.beanprovider.internal.deltaspike.metadata.builder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.hazendaz.beanprovider.internal.deltaspike.literal.AlternativeLiteral;
import com.github.hazendaz.beanprovider.internal.deltaspike.literal.AnyLiteral;
import com.github.hazendaz.beanprovider.internal.deltaspike.literal.ApplicationScopedLiteral;
import com.github.hazendaz.beanprovider.internal.deltaspike.literal.NamedLiteral;
import com.github.hazendaz.beanprovider.internal.deltaspike.literal.TypedLiteral;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Alternative;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Default;
import jakarta.enterprise.inject.Typed;
import jakarta.enterprise.inject.spi.AnnotatedCallable;
import jakarta.enterprise.inject.spi.AnnotatedConstructor;
import jakarta.enterprise.inject.spi.AnnotatedField;
import jakarta.enterprise.inject.spi.AnnotatedMethod;
import jakarta.enterprise.inject.spi.AnnotatedParameter;
import jakarta.enterprise.inject.spi.AnnotatedType;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.util.AnnotationLiteral;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * The Class AnnotatedTypeBuilderTest.
 */
class AnnotatedTypeBuilderTest {

    /**
     * Instantiates a new annotated type builder test.
     */
    AnnotatedTypeBuilderTest() {
    }

    /**
     * Test type level annotation redefinition.
     */
    @Test
    void testTypeLevelAnnotationRedefinition() {
        AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.readFromType(Cat.class);

        AnnotatedType<Cat> cat = builder.create();

        assertThat(cat).isNotNull();
        assertThat(cat.getAnnotation(Named.class)).isNotNull();
        assertThat(cat.getAnnotation(Named.class).value()).isEqualTo("cat");

        builder.addToClass(new AlternativeLiteral()).addToClass(new ApplicationScopedLiteral())
                .removeFromClass(Named.class).addToClass(new NamedLiteral("tomcat"));

        cat = builder.create();
        assertThat(cat).isNotNull();

        assertThat(cat.getAnnotations()).hasSize(3);
        assertThat(cat.isAnnotationPresent(Named.class)).isTrue();
        assertThat(cat.isAnnotationPresent(Alternative.class)).isTrue();
        assertThat(cat.isAnnotationPresent(ApplicationScoped.class)).isTrue();
        assertThat(cat.getAnnotation(Named.class).value()).isEqualTo("tomcat");

        AnnotatedMethod observerMethod = null;
        for (AnnotatedMethod m : cat.getMethods()) {
            if ("doSomeObservation".equals(m.getJavaMember().getName())) {
                observerMethod = m;
                break;
            }
        }
        assertThat(observerMethod).isNotNull();
        boolean hasObserves = false;
        for (Object paramObj : observerMethod.getParameters()) {
            AnnotatedParameter<?> param = (AnnotatedParameter<?>) paramObj;
            if (param.getAnnotation(Observes.class) != null) {
                hasObserves = true;
                break;
            }
        }
        assertThat(hasObserves).isTrue();

        {
            // test reading from an AnnotatedType
            AnnotatedTypeBuilder<Cat> builder2 = new AnnotatedTypeBuilder<>();
            builder2.readFromType(cat);
            builder2.removeFromAll(Named.class);

            final AnnotatedType<Cat> noNameCat = builder2.create();
            assertThat(noNameCat.isAnnotationPresent(Named.class)).isFalse();
            assertThat(noNameCat.getAnnotations()).hasSize(2);
        }

        {

            // test reading from an AnnotatedType in non-overwrite mode
            AnnotatedTypeBuilder<Cat> builder3 = new AnnotatedTypeBuilder<>();
            builder3.readFromType(cat, true);
            builder3.removeFromAll(Named.class);

            builder3.readFromType(cat, false);

            final AnnotatedType<Cat> namedCat = builder3.create();
            assertThat(namedCat.isAnnotationPresent(Named.class)).isTrue();
            assertThat(namedCat.getAnnotations()).hasSize(3);
        }
    }

    /**
     * Test addition of annotation.
     */
    @Test
    void testAdditionOfAnnotation() {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.readFromType(Cat.class, true);
        builder.addToClass(new TypedLiteral());

        final AnnotatedType<Cat> catAnnotatedType = builder.create();
        assertThat(catAnnotatedType.isAnnotationPresent(Typed.class)).isTrue();
    }

    /**
     * Modify annotations on constructor parameter.
     *
     * @throws NoSuchMethodException
     *             the no such method exception
     */
    @Test
    void modifyAnnotationsOnConstructorParameter() throws NoSuchMethodException {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.readFromType(Cat.class, true);
        builder.removeFromConstructorParameter(Cat.class.getConstructor(String.class, String.class), 1, Default.class);
        builder.addToConstructorParameter(Cat.class.getConstructor(String.class, String.class), 1, new AnyLiteral());

        final AnnotatedType<Cat> catAnnotatedType = builder.create();
        Set<AnnotatedConstructor<Cat>> catCtors = catAnnotatedType.getConstructors();

        assertThat(catCtors).hasSize(2);

        for (AnnotatedConstructor<Cat> ctor : catCtors) {
            if (ctor.getParameters().size() == 2) {
                List<AnnotatedParameter<Cat>> ctorParams = ctor.getParameters();

                assertThat(ctorParams.get(1).getAnnotations()).hasSize(1);
                assertThat((AnyLiteral) ctorParams.get(1).getAnnotations().toArray()[0]).isEqualTo(new AnyLiteral());
            }
        }
    }

    /**
     * Builds the valid annotation annotated type.
     */
    @Test
    void buildValidAnnotationAnnotatedType() {
        final AnnotatedTypeBuilder<Small> builder = new AnnotatedTypeBuilder<Small>();
        builder.readFromType(Small.class);
        final AnnotatedType<Small> smallAnnotatedType = builder.create();

        assertThat(smallAnnotatedType.getMethods()).hasSize(1);
        assertThat(smallAnnotatedType.getConstructors()).isEmpty();
        assertThat(smallAnnotatedType.getFields()).isEmpty();
    }

    /**
     * Test ct with multiple params.
     */
    @Test
    void testCtWithMultipleParams() {
        final AnnotatedTypeBuilder<TypeWithParamsInCt> builder = new AnnotatedTypeBuilder<TypeWithParamsInCt>();
        builder.readFromType(TypeWithParamsInCt.class);
        builder.addToClass(new AnnotationLiteral<Default>() {
        });

        AnnotatedType<TypeWithParamsInCt> newAt = builder.create();
        assertThat(newAt).isNotNull();
    }

    /**
     * Test enum with param.
     */
    @Test
    void testEnumWithParam() {
        final AnnotatedTypeBuilder<EnumWithParams> builder = new AnnotatedTypeBuilder<EnumWithParams>();
        builder.readFromType(EnumWithParams.class);
        builder.addToClass(new AnnotationLiteral<Default>() {
        });

        AnnotatedType<EnumWithParams> newAt = builder.create();
        assertThat(newAt).isNotNull();
    }

    /**
     * Test overloads and type overrides.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testOverloadsAndTypeOverrides() throws Exception {
        final AnnotatedType<Cat> sourceType = new AnnotatedTypeBuilder<Cat>().readFromType(Cat.class).create();

        final AnnotatedField<? super Cat> colorField = sourceType.getFields().stream()
                .filter(f -> "color".equals(f.getJavaMember().getName())).findFirst().orElseThrow();
        final AnnotatedMethod<? super Cat> setupMethod = sourceType.getMethods().stream()
                .filter(m -> "setup".equals(m.getJavaMember().getName())).findFirst().orElseThrow();
        final AnnotatedMethod<? super Cat> observerMethod = sourceType.getMethods().stream()
                .filter(m -> "doSomeObservation".equals(m.getJavaMember().getName())).findFirst().orElseThrow();
        final AnnotatedConstructor<Cat> injectCtor = sourceType.getConstructors().stream()
                .filter(c -> c.getParameters().size() == 2).findFirst().orElseThrow();
        final AnnotatedParameter<? super Cat> observerParameter = observerMethod.getParameters().get(0);
        final AnnotatedParameter<? super Cat> constructorParameter = injectCtor.getParameters().get(1);

        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.readFromType(Cat.class, true);
        builder.addToField(colorField, new NamedLiteral("field-name"));
        builder.removeFromField(colorField, Named.class);
        builder.addToMethod(setupMethod, new NamedLiteral("method-name"));
        builder.removeFromMethod(setupMethod, Named.class);
        builder.addToMethodParameter(observerMethod.getJavaMember(), 1, new AnyLiteral());
        builder.removeFromMethodParameter(observerMethod.getJavaMember(), 1, Any.class);
        builder.addToConstructor(injectCtor, new jakarta.enterprise.util.AnnotationLiteral<Inject>() {
        });
        builder.removeFromConstructor(injectCtor, Inject.class);
        builder.addToConstructorParameter(injectCtor.getJavaMember(), 1, new AnyLiteral());
        builder.removeFromConstructorParameter(injectCtor.getJavaMember(), 1, Any.class);
        builder.addToParameter(observerParameter, new NamedLiteral("observer-parameter"));
        builder.removeFromParameter(observerParameter, Named.class);
        builder.addToParameter(constructorParameter, new AnyLiteral());
        builder.removeFromParameter(constructorParameter, Any.class);
        builder.overrideFieldType(colorField, Object.class);
        builder.overrideParameterType(observerParameter, Object.class);
        builder.overrideParameterType(constructorParameter, Object.class);

        assertThat(builder.getJavaClass()).isEqualTo(Cat.class);
        assertThat(builder.setJavaClass(Cat.class)).isSameAs(builder);

        final AnnotatedType<Cat> updatedType = builder.create();
        final AnnotatedField<? super Cat> updatedColorField = updatedType.getFields().stream()
                .filter(f -> "color".equals(f.getJavaMember().getName())).findFirst().orElseThrow();
        final AnnotatedMethod<? super Cat> updatedObserverMethod = updatedType.getMethods().stream()
                .filter(m -> "doSomeObservation".equals(m.getJavaMember().getName())).findFirst().orElseThrow();
        final AnnotatedConstructor<Cat> updatedInjectCtor = updatedType.getConstructors().stream()
                .filter(c -> c.getParameters().size() == 2).findFirst().orElseThrow();

        assertThat(updatedColorField.getBaseType()).isEqualTo(Object.class);
        assertThat(updatedObserverMethod.getParameters().get(0).getBaseType()).isEqualTo(Object.class);
        assertThat(updatedInjectCtor.getParameters().get(1).getBaseType()).isEqualTo(Object.class);
    }

    /**
     * Test validation and missing members.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testValidationAndMissingMembers() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        final Method toStringMethod = Object.class.getDeclaredMethod("toString");
        final Method observerMethod = Cat.class.getDeclaredMethod("doSomeObservation", Cat.class, BeanManager.class);
        final Constructor<Cat> injectCtor = Cat.class.getConstructor(String.class, String.class);
        final Field colorField = Cat.class.getDeclaredField("color");
        final Field valueField = String.class.getDeclaredField("value");

        assertThatThrownBy(() -> builder.readFromType((Class<Cat>) null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.readFromType((AnnotatedType<Cat>) null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.removeFromAll(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.removeFromField(valueField, Named.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.removeFromMethod(toStringMethod, Named.class))
                .isInstanceOf(IllegalArgumentException.class);

        builder.readFromType(Cat.class, true);
        assertThatThrownBy(() -> builder.removeFromMethodParameter(observerMethod, 2, Named.class))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> builder.overrideFieldType((Field) null, Object.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.overrideFieldType(colorField, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.overrideMethodParameterType(null, 0, Object.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.overrideMethodParameterType(observerMethod, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.overrideConstructorParameterType(null, 0, Object.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.overrideConstructorParameterType(injectCtor, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * The Class TypeWithParamsInCt.
     */
    public static class TypeWithParamsInCt {

        /**
         * Instantiates a new type with params in ct.
         *
         * @param a
         *            the a
         * @param b
         *            the b
         * @param c
         *            the c
         */
        public TypeWithParamsInCt(String a, int b, String c) {
            // all fine
        }
    }

    /**
     * The Enum EnumWithParams.
     */
    public enum EnumWithParams {

        /** The value. */
        VALUE("A");

        /**
         * Instantiates a new enum with params.
         *
         * @param val
         *            the val
         */
        EnumWithParams(String val) {
            // all fine
        }
    }

    /**
     * Test exception performance.
     */
    @Test
    void testExceptionPerformance() {
        long start = System.nanoTime();
        long val = -230349823423L;
        Exception e = new Exception("static");
        for (int i = 0; i < 10_000_000; i++) {
            try {
                val += 19;
                throw e;
            } catch (Exception e2) {
                // do nothing
            }
        }
        long end = System.nanoTime();
        System.out.println("Exeptions took ms " + TimeUnit.NANOSECONDS.toMillis(end - start));
    }

    /**
     * The Class Everything.
     */
    @Named("everything")
    static class Everything {

        /** The value. */
        @Named("field")
        private String value;

        /**
         * Instantiates a new everything.
         *
         * @param value
         *            the value
         */
        @Named("ctor")
        public Everything(@Named("param") String value) {
            this.value = value;
        }

        /**
         * Do stuff.
         *
         * @param value
         *            the value
         */
        @Named("method")
        public void doStuff(@Named("methodParam") String value) {
            this.value = value;
        }
    }

    /**
     * The Class FakeAnnotatedCallable.
     */
    private static final class FakeAnnotatedCallable implements AnnotatedCallable<Cat> {
        /**
         * Instantiates a new fake annotated callable.
         */
        private FakeAnnotatedCallable() {
        }

        @Override
        public List<AnnotatedParameter<Cat>> getParameters() {
            return List.of();
        }

        @Override
        public AnnotatedType<Cat> getDeclaringType() {
            return null;
        }

        @Override
        public Member getJavaMember() {
            try {
                return Cat.class.getDeclaredField("color");
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public boolean isStatic() {
            return false;
        }

        @Override
        public Type getBaseType() {
            return Object.class;
        }

        @Override
        public Set<Type> getTypeClosure() {
            return Set.of();
        }

        @Override
        public <T extends Annotation> T getAnnotation(Class<T> annotationType) {
            return null;
        }

        @Override
        public Set<Annotation> getAnnotations() {
            return Set.of();
        }

        @Override
        public boolean isAnnotationPresent(Class<? extends Annotation> annotationType) {
            return false;
        }

        @Override
        public <T extends Annotation> Set<T> getAnnotations(Class<T> annotationType) {
            return null;
        }
    }

    /**
     * The Class FakeAnnotatedParameter.
     */
    private static final class FakeAnnotatedParameter implements AnnotatedParameter<Cat> {
        /**
         * Instantiates a new fake annotated parameter.
         */
        private FakeAnnotatedParameter() {
        }

        @Override
        public AnnotatedCallable<Cat> getDeclaringCallable() {
            return new FakeAnnotatedCallable();
        }

        @Override
        public int getPosition() {
            return 0;
        }

        @Override
        public Type getBaseType() {
            return Object.class;
        }

        @Override
        public Set<Type> getTypeClosure() {
            return Set.of();
        }

        @Override
        public <T extends Annotation> T getAnnotation(Class<T> annotationType) {
            return null;
        }

        @Override
        public Set<Annotation> getAnnotations() {
            return Set.of();
        }

        @Override
        public boolean isAnnotationPresent(Class<? extends Annotation> annotationType) {
            return false;
        }
    }

    /**
     * Test add to members creates new entry when not present.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testAddToMembersCreatesNewEntryWhenNotPresent() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.setJavaClass(Cat.class);

        final Field colorField = Cat.class.getDeclaredField("color");
        builder.addToField(colorField, new NamedLiteral("first-color"));

        final Method setupMethod = Cat.class.getDeclaredMethod("setup");
        builder.addToMethod(setupMethod, new NamedLiteral("first-setup"));

        final Constructor<Cat> noArgCtor = Cat.class.getConstructor();
        builder.addToConstructor(noArgCtor, new NamedLiteral("first-ctor"));

        final AnnotatedType<Cat> type = builder.create();

        final AnnotatedField<? super Cat> updatedColorField = type.getFields().stream()
                .filter(f -> "color".equals(f.getJavaMember().getName())).findFirst().orElseThrow();
        assertThat(updatedColorField.getAnnotation(Named.class).value()).isEqualTo("first-color");
    }

    /**
     * Test add to method and constructor parameter creates new entries.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testAddToMethodAndConstructorParameterCreatesNewEntries() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.setJavaClass(Cat.class);

        final Method observerMethod = Cat.class.getDeclaredMethod("doSomeObservation", Cat.class, BeanManager.class);
        builder.addToMethodParameter(observerMethod, 0, new AnyLiteral());

        final Constructor<Cat> injectCtor = Cat.class.getConstructor(String.class, String.class);
        builder.addToConstructorParameter(injectCtor, 0, new AnyLiteral());

        assertThat(builder.create()).isNotNull();
    }

    /**
     * Test remove from method parameter when method missing.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testRemoveFromMethodParameterWhenMethodMissing() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        final Method setupMethod = Cat.class.getDeclaredMethod("setup");

        assertThatThrownBy(() -> builder.removeFromMethodParameter(setupMethod, 0, Named.class))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Test remove from constructor parameter when constructor missing.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testRemoveFromConstructorParameterWhenConstructorMissing() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        final Constructor<Cat> noArgCtor = Cat.class.getConstructor();

        assertThat(builder.removeFromConstructorParameter(noArgCtor, 0, Named.class)).isSameAs(builder);
    }

    /**
     * Test remove from constructor parameter position missing is noop.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testRemoveFromConstructorParameterPositionMissingIsNoop() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.readFromType(Cat.class, true);
        final Constructor<Cat> injectCtor = Cat.class.getConstructor(String.class, String.class);

        // constructor is present, but the requested position doesn't exist -> no-op, no exception
        assertThat(builder.removeFromConstructorParameter(injectCtor, 99, Named.class)).isSameAs(builder);
    }

    /**
     * Test parameter on non method non constructor member throws.
     */
    @Test
    void testParameterOnNonMethodNonConstructorMemberThrows() {
        final AnnotatedParameter<Cat> fakeParameter = new FakeAnnotatedParameter();

        assertThatThrownBy(() -> new AnnotatedTypeBuilder<Cat>().removeFromParameter(fakeParameter, Named.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnnotatedTypeBuilder<Cat>().addToParameter(fakeParameter, new AnyLiteral()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnnotatedTypeBuilder<Cat>().overrideParameterType(fakeParameter, Object.class))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Test override parameter type second call reuses existing map.
     *
     * @throws Exception
     *             the exception
     */
    @Test
    void testOverrideParameterTypeSecondCallReusesExistingMap() throws Exception {
        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.setJavaClass(Cat.class);

        final Method observerMethod = Cat.class.getDeclaredMethod("doSomeObservation", Cat.class, BeanManager.class);
        builder.overrideMethodParameterType(observerMethod, 0, Object.class);
        // second call on the same method must reuse the already-created map entry
        builder.overrideMethodParameterType(observerMethod, 1, BeanManager.class);

        final Constructor<Cat> injectCtor = Cat.class.getConstructor(String.class, String.class);
        builder.overrideConstructorParameterType(injectCtor, 0, Object.class);
        // second call on the same constructor must reuse the already-created map entry
        builder.overrideConstructorParameterType(injectCtor, 1, Object.class);

        assertThat(builder.create()).isNotNull();
    }

    /**
     * Test read from type class overwrite false covers all element branches.
     */
    @Test
    void testReadFromTypeClassOverwriteFalseCoversAllElementBranches() {
        final AnnotatedTypeBuilder<Everything> builder = new AnnotatedTypeBuilder<>();
        // first pass: overwrite=false, nothing present yet -> every annotation gets added
        builder.readFromType(Everything.class, false);
        // second pass: overwrite=false, every annotation already present -> every branch now skips
        builder.readFromType(Everything.class, false);

        final AnnotatedType<Everything> type = builder.create();
        assertThat(type.getAnnotation(Named.class).value()).isEqualTo("everything");
    }

    /**
     * Test read from annotated type twice overwrites existing annotation.
     */
    @Test
    void testReadFromAnnotatedTypeTwiceOverwritesExistingAnnotation() {
        final AnnotatedType<Cat> sourceType = new AnnotatedTypeBuilder<Cat>().readFromType(Cat.class).create();

        final AnnotatedTypeBuilder<Cat> builder = new AnnotatedTypeBuilder<>();
        builder.readFromType(sourceType, true);
        // reading again with overwrite=true while the annotation is already present exercises the
        // overwriteExisting branch in mergeAnnotationsOnElement
        builder.readFromType(sourceType, true);

        final AnnotatedType<Cat> type = builder.create();
        assertThat(type.getAnnotation(Named.class).value()).isEqualTo("cat");
    }

}
