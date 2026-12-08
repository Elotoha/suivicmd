package fr.elotoha.suivicommandes;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

final class Order {
    enum Status { ON_TIME, DUE_TODAY, LATE, RECEIVED }

    final long id;
    final String merchant;
    final String description;
    final String place;
    final LocalDate orderedOn;
    final LocalDate expectedOn;
    final LocalDate receivedOn;
    final Long priceCents;

    Order(long id, String merchant, String description, String place, LocalDate orderedOn,
          LocalDate expectedOn, LocalDate receivedOn, Long priceCents) {
        this.id = id;
        this.merchant = merchant;
        this.description = description;
        this.place = place;
        this.orderedOn = orderedOn;
        this.expectedOn = expectedOn;
        this.receivedOn = receivedOn;
        this.priceCents = priceCents;
    }

    long elapsedDays(LocalDate today) {
        LocalDate until = receivedOn == null ? today : receivedOn;
        return Math.max(0, ChronoUnit.DAYS.between(orderedOn, until));
    }

    Status statusOn(LocalDate today) {
        if (receivedOn != null) return Status.RECEIVED;
        if (expectedOn.isBefore(today)) return Status.LATE;
        if (expectedOn.equals(today)) return Status.DUE_TODAY;
        return Status.ON_TIME;
    }
}
