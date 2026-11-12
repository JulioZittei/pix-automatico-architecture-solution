package br.com.anybank.pixautomatico.domain.model.commons;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class DeterministicUuidTest {

    @Test
    void should_GenerateDeterministicStandardUuid_When_SameRecurrenceIdProvided() {
        RecurrenceId recurrenceId = new RecurrenceId("RR2222222220240429njua7shf40k");

        UUID first = DeterministicUuid.fromRecurrenceId(recurrenceId);
        UUID second = DeterministicUuid.fromRecurrenceId(recurrenceId);
        UUID expected = UUID.nameUUIDFromBytes("RR2222222220240429njua7shf40k".getBytes(StandardCharsets.UTF_8));

        assertThat(first)
                .isEqualTo(second)
                .isEqualTo(expected);
        assertThat(first.version()).isEqualTo(3);
    }

    @Test
    void should_GenerateDifferentUuids_When_DifferentRecurrenceIdsProvided() {
        UUID first = DeterministicUuid.fromRecurrenceId(new RecurrenceId("RR2222222220240429njua7shf40k"));
        UUID second = DeterministicUuid.fromRecurrenceId(new RecurrenceId("RN2222222220240429njua7shf40k"));

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void should_GenerateDeterministicUuid_When_PayerAccountHasBranchOrNoBranch() {
        PayerAccount withBranch = new PayerAccount("0001", "1111108");
        PayerAccount sameWithBranch = new PayerAccount("0001", "1111108");
        PayerAccount withoutBranch = new PayerAccount(null, "1111108");

        UUID uuidWithBranch = DeterministicUuid.fromPayerAccount(withBranch);
        UUID uuidSameWithBranch = DeterministicUuid.fromPayerAccount(sameWithBranch);
        UUID uuidWithoutBranch = DeterministicUuid.fromPayerAccount(withoutBranch);

        assertThat(uuidWithBranch)
                .isEqualTo(uuidSameWithBranch)
                .isEqualTo(UUID.nameUUIDFromBytes("0001:1111108".getBytes(StandardCharsets.UTF_8)))
                .isNotEqualTo(uuidWithoutBranch);
        assertThat(uuidWithoutBranch)
                .isEqualTo(UUID.nameUUIDFromBytes(":1111108".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void should_GenerateDeterministicFallbackUuid_When_RawStringProvided() {
        UUID uuid = DeterministicUuid.fromRawKey("RAW-KEY-01");

        assertThat(uuid).isEqualTo(UUID.nameUUIDFromBytes("RAW-KEY-01".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void should_GenerateDeterministicUuid_When_CompositeKeyProvided() {
        UUID first = DeterministicUuid.fromCompositeKey("EXPIRATION", "RR2222222220240429njua7shf40k");
        UUID second = DeterministicUuid.fromCompositeKey("EXPIRATION", "RR2222222220240429njua7shf40k");
        UUID expected = UUID.nameUUIDFromBytes("EXPIRATION#RR2222222220240429njua7shf40k".getBytes(StandardCharsets.UTF_8));

        assertThat(first)
                .isEqualTo(second)
                .isEqualTo(expected);
    }

    @Test
    void should_ThrowNullPointerException_When_InputsAreNull() {
        assertThatNullPointerException().isThrownBy(() -> DeterministicUuid.fromRecurrenceId(null));
        assertThatNullPointerException().isThrownBy(() -> DeterministicUuid.fromPayerAccount(null));
        assertThatNullPointerException().isThrownBy(() -> DeterministicUuid.fromRawKey(null));
        assertThatNullPointerException().isThrownBy(() -> DeterministicUuid.fromCompositeKey(null, "key"));
        assertThatNullPointerException().isThrownBy(() -> DeterministicUuid.fromCompositeKey("EXPIRATION", null));
    }
}

