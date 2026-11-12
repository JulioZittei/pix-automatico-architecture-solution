package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.util.Arrays;

public enum JourneyType {
    JOURNEY_1(1),
    JOURNEY_2(2),
    JOURNEY_3(3),
    JOURNEY_4(4);

    private final int number;

    JourneyType(int number) {
        this.number = number;
    }

    public int number() {
        return number;
    }

    public boolean isQrCodeJourney() {
        return this != JOURNEY_1;
    }

    public static JourneyType fromNumber(int journeyNumber) {
        return Arrays.stream(values())
                .filter(item -> item.number == journeyNumber)
                .findFirst()
                .orElseThrow(() -> new DomainValidationException("Invalid journey number: " + journeyNumber, RejectionReason.CH16));
    }

    public static JourneyType fromQrCodeJourneyNumber(int journeyNumber) {
        JourneyType journey = fromNumber(journeyNumber);
        if (!journey.isQrCodeJourney()) {
            throw new DomainValidationException("QR Code flow only supports journeys 2, 3, or 4", RejectionReason.CH16);
        }
        return journey;
    }
}

