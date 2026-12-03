package dev.trysac.qa.support;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Shared Jackson 3 mappers: JSON for results and schemas, YAML for the L42 catalogue. */
public final class Json {

  /** Reads and writes JSON. */
  public static final ObjectMapper MAPPER = JsonMapper.builder().build();

  /** Reads the YAML catalogue files into the same tree model. */
  public static final ObjectMapper YAML = YAMLMapper.builder().build();

  private Json() {}
}
