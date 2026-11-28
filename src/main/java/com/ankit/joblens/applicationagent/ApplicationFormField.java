package com.ankit.joblens.applicationagent;

import java.util.List;

public record ApplicationFormField(
    String id,
    String label,
    String type,
    boolean required,
    boolean hasValue,
    List<String> options) {}
