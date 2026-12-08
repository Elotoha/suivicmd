package fr.elotoha.suivicommandes;

import java.time.LocalDate;

final class Order {
    enum Status { ON_TIME, DUE_TODAY, LATE, RECEIVED }

    final long id;
    final String merchant;
    final String description;
    final String place;
    final LocalDate orderedOn;
    final LocalDate expectedOn;
    final LocalDate receivedOn;

    Order(long id, String merchant, String description, String place, LocalDate orderedOn,
          LocalDate expectedOn, LocalDate receivedOn) {
        this.id = id;
        this.merchant = merchant;
        this.description = description;
        this.place = place;
        this.orderedOn = orderedOn;
        this.expectedOn = expectedOn;
        this.receivedOn = receivedOn;
    }

    Status statusOn(LocalDate today) {
        if (receivedOn != null) return Status.RECEIVED;
        if (expectedOn.isBefore(today)) return Status.LATE;
        if (expectedOn.equals(today)) return Status.DUE_TODAY;
        return Status.ON_TIME;
    }
}
