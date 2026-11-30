package br.com.fuelfinder.review.adapter.in.web;

import br.com.fuelfinder.review.adapter.in.web.dto.RemovalRequest;
import br.com.fuelfinder.review.application.port.in.ManageReviewsUseCase;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

/**
 * Moderacao posterior (2.38). O papel ADMIN e exigido
 * para todo /api/v1/admin/**.
 */
@RestController
@RequestMapping("/api/v1/admin/reviews/{reviewId}")
@Tag(name = "Reviews (admin)", description = "Review moderation, ADMIN only")
@SecurityRequirement(name = "bearerAuth")
public class AdminReviewController {

    private final ManageReviewsUseCase manage;

    public AdminReviewController(ManageReviewsUseCase manage) {
        this.manage = Objects.requireNonNull(manage);
    }

    @PostMapping(value = "/removal", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "removeReview", summary = "Remove an inappropriate review (audited)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Review removed"),
            @ApiResponse(responseCode = "403", description = "Not an ADMIN"),
            @ApiResponse(responseCode = "404", description = "Unknown review (REVIEW_NOT_FOUND)"),
            @ApiResponse(responseCode = "409", description = "Already deleted or removed (INVALID_REVIEW_STATE)")
    })
    public void remove(
            @PathVariable UUID reviewId,
            @Valid @RequestBody RemovalRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        manage.remove(reviewId, UUID.fromString(jwt.getSubject()), request.reason(), request.note());
    }
}
