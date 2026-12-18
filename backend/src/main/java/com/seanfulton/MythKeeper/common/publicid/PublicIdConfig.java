package com.seanfulton.MythKeeper.common.publicid;

import java.util.Set;

import org.springdoc.core.customizers.ParameterCustomizer;
import org.springdoc.core.customizers.PropertyCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.core.convert.converter.ConditionalGenericConverter;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import io.swagger.v3.oas.models.media.StringSchema;
import lombok.RequiredArgsConstructor;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.deser.std.StdDeserializer;
import tools.jackson.databind.introspect.Annotated;
import tools.jackson.databind.introspect.NopAnnotationIntrospector;
import tools.jackson.databind.module.SimpleModule;

/** Makes {@link PublicId} work in URLs and in JSON bodies, and shows those ids as text in the API docs. */
@Configuration
@RequiredArgsConstructor
public class PublicIdConfig implements WebMvcConfigurer {

    // Looked up lazily: the JSON mapper and web configuration are built before the database is.
    private final ObjectProvider<PublicIdResolver> resolver;

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new FromUrl(resolver));
    }

    @Bean
    JacksonModule publicIdModule() {
        return new SimpleModule("public-ids") {
            @Override
            public void setupModule(SetupContext context) {
                super.setupModule(context);
                context.insertAnnotationIntrospector(new Introspector(resolver));
            }
        };
    }

    @Bean
    ParameterCustomizer publicIdParameters() {
        return (parameter, method) -> {
            if (parameter != null && method.hasParameterAnnotation(PublicId.class)) {
                parameter.setSchema(new StringSchema());
            }
            return parameter;
        };
    }

    @Bean
    PropertyCustomizer publicIdProperties() {
        return (property, type) -> {
            if (type.getCtxAnnotations() != null) {
                for (var annotation : type.getCtxAnnotations()) {
                    if (annotation instanceof PublicId) {
                        return new StringSchema().name(property.getName());
                    }
                }
            }
            return property;
        };
    }

    private record FromUrl(ObjectProvider<PublicIdResolver> resolver) implements ConditionalGenericConverter {

        @Override
        public boolean matches(TypeDescriptor source, TypeDescriptor target) {
            return target.hasAnnotation(PublicId.class);
        }

        @Override
        public Set<ConvertiblePair> getConvertibleTypes() {
            return Set.of(new ConvertiblePair(String.class, Long.class));
        }

        @Override
        public Object convert(Object source, TypeDescriptor sourceType, TypeDescriptor target) {
            String text = (String) source;
            return text == null || text.isBlank()
                    ? null
                    : resolver.getObject().resolve(target.getAnnotation(PublicId.class).value(), text);
        }
    }

    private static final class Introspector extends NopAnnotationIntrospector {

        private final transient ObjectProvider<PublicIdResolver> resolver;

        private Introspector(ObjectProvider<PublicIdResolver> resolver) {
            this.resolver = resolver;
        }

        @Override
        public Object findDeserializer(MapperConfig<?> config, Annotated annotated) {
            PublicId publicId = annotated.getAnnotation(PublicId.class);
            return publicId == null ? null : new FromJson(resolver, publicId.value());
        }
    }

    private static final class FromJson extends StdDeserializer<Long> {

        private final transient ObjectProvider<PublicIdResolver> resolver;

        private final Class<? extends PublicEntity> entity;

        private FromJson(ObjectProvider<PublicIdResolver> resolver, Class<? extends PublicEntity> entity) {
            super(Long.class);
            this.resolver = resolver;
            this.entity = entity;
        }

        @Override
        public Long deserialize(JsonParser parser, DeserializationContext context) {
            // A number is never a public id, even if it would be a real row.
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                context.reportInputMismatch(this, "Expected an id as text");
            }
            String text = parser.getString();
            return text.isBlank() ? null : resolver.getObject().resolve(entity, text);
        }
    }
}
