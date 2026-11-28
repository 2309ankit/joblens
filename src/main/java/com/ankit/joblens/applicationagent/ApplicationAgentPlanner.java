package com.ankit.joblens.applicationagent;

import com.ankit.joblens.intelligence.CandidateProfileConfig;

public interface ApplicationAgentPlanner {
  ApplicationAgentPlan plan(
      ApplicationAgentPlanRequest request, CandidateProfileConfig candidateProfile);
}
