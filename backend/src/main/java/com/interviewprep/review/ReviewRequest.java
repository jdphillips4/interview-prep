package com.interviewprep.review;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** @param id made by the browser, once per card shown. Sending it again changes nothing. */
public record ReviewRequest(@NotNull UUID id, @NotNull Long cardId, @NotNull Rating rating) {
}
