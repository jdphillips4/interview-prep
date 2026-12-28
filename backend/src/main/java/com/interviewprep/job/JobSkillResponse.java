package com.interviewprep.job;

/** A skill the job asks for, with the words in the posting that show it. */
public record JobSkillResponse(long id, String name, String category, String importance, String evidence) {
}
