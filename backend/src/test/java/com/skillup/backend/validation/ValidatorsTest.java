package com.skillup.backend.validation;

import com.skillup.backend.exception.ApiException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidatorsTest {

    @ParameterizedTest
    @ValueSource(strings = {"+21622333444", "+216 22 333 444", "+216-22-333-444", "00216 22 333 444", " +216.22.333.444 "})
    void acceptsTunisianPhones(String raw) {
        assertThat(Validators.tunisianPhone(raw)).isEqualTo("+21622333444");
    }

    @ParameterizedTest
    @ValueSource(strings = {"22333444", "+2162233344", "+216223334445", "+216 22 333 44a", "+33612345678", "216 22 333 444", "+216+2233344"})
    void rejectsOtherPhones(String raw) {
        assertThatThrownBy(() -> Validators.tunisianPhone(raw)).isInstanceOf(ApiException.class);
    }

    @Test
    void validatesEmails() {
        assertThat(Validators.email("  Amira.B@Test.TN ")).isEqualTo("amira.b@test.tn");
        for (String bad : new String[]{"a@b", "a..b@x.com", "x@y.c", "a b@x.com", ".a@x.com", "a@-x.com"}) {
            assertThatThrownBy(() -> Validators.email(bad)).as(bad).isInstanceOf(ApiException.class);
        }
    }

    @Test
    void enforcesPasswordPolicy() {
        assertThat(Validators.password("Str0ng!Pass", "Str0ng!Pass", "amira@test.tn")).isEqualTo("Str0ng!Pass");
        String[] bad = {"short1!", "password1!", "PASSWORD1!", "Password!!", "Password11", " Str0ng!Pass", "Amira123!x", "A1!" + "a".repeat(75)};
        for (String pw : bad) {
            assertThatThrownBy(() -> Validators.password(pw, pw, "amira@test.tn")).as(pw).isInstanceOf(ApiException.class);
        }
        assertThatThrownBy(() -> Validators.password("Str0ng!Pass", "Other!Pass1", null)).isInstanceOf(ApiException.class);
    }

    @Test
    void validatesNamesAndUrls() {
        assertThat(Validators.personName("  Jean-Luc   O'Neil ")).isEqualTo("Jean-Luc O'Neil");
        assertThat(Validators.personName("Amira Ben Salah")).isEqualTo("Amira Ben Salah");
        assertThatThrownBy(() -> Validators.personName("J0hn")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Validators.personName("<script>")).isInstanceOf(ApiException.class);
        assertThat(Validators.optionalUrl("", "x")).isNull();
        assertThatThrownBy(() -> Validators.optionalUrl("acme", "x")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Validators.linkedin("https://example.com/in/a")).isInstanceOf(ApiException.class);
        assertThat(Validators.linkedin("https://www.linkedin.com/in/amira")).isNotNull();
    }
}
