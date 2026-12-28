package com.interviewprep.skill;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillService {

	private final SkillRepository skills;

	public SkillService(SkillRepository skills) {
		this.skills = skills;
	}

	@Transactional(readOnly = true)
	public List<SkillResponse> listSkills() {
		return skills.findAllByOrderByCanonicalNameAsc().stream().map(SkillResponse::from).toList();
	}

}
