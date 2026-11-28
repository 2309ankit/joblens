package com.ankit.joblens.applicationagent;

import com.ankit.joblens.intelligence.CandidateProfileConfig;

public interface CoverLetterGenerator {
  String promptVersion();

  GeneratedCoverLetter generate(CoverLetterInput input, CandidateProfileConfig candidateProfile);
}
