package br.com.fuelfinder.review.adapter.in.web.dto;

import java.util.List;

public record ReviewPageResponse(List<ReviewResponse> items, int page, int size, long total) {
}
