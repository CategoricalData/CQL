package catdata.cql;

public enum Kind {
  CONSTRAINTS,
  TYPESIDE, // (TypeSide.class, TyExp.class),
  SCHEMA, // (Schema.class, SchExp.class),
  INSTANCE, // (Instance.class, InstExp.class),
  MAPPING, // (Mapping.class, MapExp.class),
  TRANSFORM, // (Transform.class, TransExp.class),
  QUERY, // (Query.class, QueryExp.class),
  PRAGMA, // (Pragma.class, PragmaExp.class),
  GRAPH, // (DMG.class, GraphExp.class),
  COMMENT,
  SCHEMA_COLIMIT,
  THEORY_MORPHISM,
  APG_typeside,
  APG_instance,
  APG_morphism,
  APG_mapping,
  APG_schema;

  // (Comment.class, CommentExp.class);

  @Override
  public String toString() {
    return switch (this) {
	case INSTANCE -> "instance";
	case MAPPING -> "mapping";
	case PRAGMA -> "command";
	case QUERY -> "query";
	case SCHEMA -> "schema";
	case TRANSFORM -> "transform";
	case TYPESIDE -> "typeside";
	case GRAPH -> "graph";
	case COMMENT -> "comment";
	case SCHEMA_COLIMIT -> "schema_colimit";
	case CONSTRAINTS -> "constraints";
	case THEORY_MORPHISM -> "theory_morphism";
	case APG_instance -> "apg_instance";
	case APG_morphism -> "apg_morphism";
	case APG_typeside -> "apg_typeside";
	case APG_schema -> "apg_schema";
	case APG_mapping -> "apg_mapping";
	default -> throw new RuntimeException();
	};
  }
}
