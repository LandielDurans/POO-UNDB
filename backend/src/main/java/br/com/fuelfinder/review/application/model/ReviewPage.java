package br.com.fuelfinder.review.application.model;

import br.com.fuelfinder.review.domain.model.Review;

import java.util.List;

public record ReviewPage(List<Review> items, int page, int size, long total) {

    public ReviewPage {
        items = List.copyOf(items);
    }
}
