package com.flx.porto.roastflow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// springdoc names OpenAPI schemas by simple class name: two DTO records with one name silently share a schema,
// and the frontend types generated from it are wrong for one of them (found with TracedPurchase).
class ApiSchemaNameUniquenessTest {

    @Test
    void shouldGiveEveryRecordAUniqueSimpleName() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((reader, factory) -> "java.lang.Record".equals(reader.getClassMetadata().getSuperClassName()));

        Map<String, java.util.List<String>> byName = scanner.findCandidateComponents("com.flx.porto.roastflow").stream()
                .map(BeanDefinition::getBeanClassName)
                .filter(name -> !name.contains("Test"))
                .collect(Collectors.groupingBy(name -> name.substring(Math.max(name.lastIndexOf('.'), name.lastIndexOf('$')) + 1)));

        assertThat(byName).as("records scanned").hasSizeGreaterThan(50);
        assertThat(byName.values()).as("records sharing a simple name").allSatisfy(classes -> assertThat(classes).hasSize(1));
    }
}
