package io.github.windowispark.rightsalert.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DartPropertiesTest {

    @Test
    void 키가_비어_있으면_없는_것으로_본다() {
        assertThat(new DartProperties(null, "u").hasApiKey()).isFalse();
        assertThat(new DartProperties("   ", "u").hasApiKey()).isFalse();
    }

    @Test
    void 키가_있으면_있는_것으로_본다() {
        assertThat(new DartProperties("abc", "u").hasApiKey()).isTrue();
    }
}
