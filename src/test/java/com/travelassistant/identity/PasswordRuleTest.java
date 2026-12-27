package com.travelassistant.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.shared.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Password rule (BR1.14, S1.11): twelve characters, at least one letter and one digit. */
class PasswordRuleTest {

  @Test
  void acceptsTwelveCharactersWithLetterAndDigit() {
    assertThatCode(() -> PasswordRule.requireValid("Passw0rd1234")).doesNotThrowAnyException();
  }

  @Test
  void refusesElevenCharacters() {
    assertRefused("Passw0rd123", "Password must be at least 12 characters.");
  }

  @Test
  void refusesPasswordWithoutLetter() {
    assertRefused("123456789012", "Password must include at least one letter.");
  }

  @Test
  void refusesPasswordWithoutDigit() {
    assertRefused("PasswordOnly", "Password must include at least one digit.");
  }

  @Test
  void refusesNullPassword() {
    assertThatThrownBy(() -> PasswordRule.requireValid(null))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              org.assertj.core.api.Assertions.assertThat(refusal.getCode())
                  .isEqualTo("PASSWORD_RULE");
              org.assertj.core.api.Assertions.assertThat(refusal.getStatus())
                  .isEqualTo(HttpStatus.BAD_REQUEST);
            });
  }

  @Test
  void refusalNeverEchoesThePassword() {
    String candidate = "short1";
    assertThatThrownBy(() -> PasswordRule.requireValid(candidate))
        .satisfies(
            failure ->
                org.assertj.core.api.Assertions.assertThat(failure.getMessage())
                    .doesNotContain(candidate));
  }

  private static void assertRefused(String candidate, String expectedDetail) {
    assertThatThrownBy(() -> PasswordRule.requireValid(candidate))
        .isInstanceOfSatisfying(
            ApiException.class,
            refusal -> {
              org.assertj.core.api.Assertions.assertThat(refusal.getCode())
                  .isEqualTo("PASSWORD_RULE");
              org.assertj.core.api.Assertions.assertThat(refusal.getMessage())
                  .isEqualTo(expectedDetail);
            });
  }
}
