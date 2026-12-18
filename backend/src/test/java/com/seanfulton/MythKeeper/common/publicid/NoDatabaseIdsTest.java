package com.seanfulton.MythKeeper.common.publicid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;

/**
 * Database ids must not leave the server. Follows every type a controller returns or accepts (and
 * the WebSocket events) and fails when a number is called an id without being a {@link PublicId}.
 */
class NoDatabaseIdsTest {

    private static final String ROOT = "com.seanfulton.MythKeeper";

    @Test
    void responsesAndEvents_haveNoNumericIds() {
        Set<Class<?>> types = new HashSet<>();
        collect(LiveEvent.class, types);
        for (Method method : endpoints()) {
            collect(method.getGenericReturnType(), types);
        }
        assertTrue(types.size() > 15, "expected to find the response types, got " + types);

        List<String> leaks = new ArrayList<>();
        for (Class<?> type : types) {
            for (Field field : fields(type)) {
                if (isNumericId(field.getName(), field.getGenericType())) {
                    leaks.add(type.getSimpleName() + "." + field.getName());
                }
                if (PublicEntity.class.isAssignableFrom(field.getType())) {
                    leaks.add(type.getSimpleName() + "." + field.getName() + " is an entity");
                }
            }
        }
        assertEquals(List.of(), leaks, "these fields show a database id");
    }

    @Test
    void urlsAndRequestBodies_takePublicIds() {
        Set<Class<?>> bodies = new HashSet<>();
        List<String> leaks = new ArrayList<>();
        for (Method method : endpoints()) {
            for (Parameter parameter : method.getParameters()) {
                if (parameter.isAnnotationPresent(RequestBody.class)) {
                    collect(parameter.getParameterizedType(), bodies);
                } else if ((parameter.isAnnotationPresent(PathVariable.class) || parameter.isAnnotationPresent(RequestParam.class))
                        && isNumber(parameter.getType()) && !isPublicId(parameter)) {
                    leaks.add(method.getDeclaringClass().getSimpleName() + "." + method.getName() + ": " + parameter.getName());
                }
            }
        }
        for (Class<?> body : bodies) {
            for (Field field : fields(body)) {
                if (isNumericId(field.getName(), field.getGenericType()) && !isPublicId(field)) {
                    leaks.add(body.getSimpleName() + "." + field.getName());
                }
            }
        }
        assertEquals(List.of(), leaks, "these take a database id; add @PublicId");
    }

    private static List<Method> endpoints() {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Method> methods = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents(ROOT)) {
            try {
                for (Method method : Class.forName(bean.getBeanClassName()).getDeclaredMethods()) {
                    if (Modifier.isPublic(method.getModifiers()) && !method.isSynthetic()) {
                        methods.add(method);
                    }
                }
            } catch (ClassNotFoundException ex) {
                throw new IllegalStateException(ex);
            }
        }
        assertTrue(methods.size() > 50, "expected to find the controllers");
        return methods;
    }

    /** Adds the type and every type of ours it contains, also inside lists and maps. */
    private static void collect(Type type, Set<Class<?>> found) {
        if (type instanceof ParameterizedType generic) {
            collect(generic.getRawType(), found);
            for (Type argument : generic.getActualTypeArguments()) {
                collect(argument, found);
            }
        } else if (type instanceof Class<?> c && c.getName().startsWith(ROOT) && !c.isEnum() && found.add(c)) {
            for (Field field : fields(c)) {
                collect(field.getGenericType(), found);
            }
        }
    }

    private static List<Field> fields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    fields.add(field);
                }
            }
        }
        return fields;
    }

    private static boolean isNumericId(String name, Type type) {
        boolean namedId = name.equals("id") || name.endsWith("Id") || name.equals("ids") || name.endsWith("Ids");
        boolean number = type instanceof Class<?> c && isNumber(c);
        if (type instanceof ParameterizedType generic) {
            for (Type argument : generic.getActualTypeArguments()) {
                number |= argument instanceof Class<?> c && isNumber(c);
            }
        }
        return namedId && number;
    }

    private static boolean isNumber(Class<?> type) {
        return Number.class.isAssignableFrom(type) || type == long.class || type == int.class;
    }

    private static boolean isPublicId(AnnotatedElement element) {
        return element.isAnnotationPresent(PublicId.class);
    }
}
