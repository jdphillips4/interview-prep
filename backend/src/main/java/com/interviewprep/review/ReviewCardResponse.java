package com.interviewprep.review;

/** A card to review. The answer comes along, so revealing it is instant. */
public record ReviewCardResponse(long cardId, String skill, String question, String answer) {
}
