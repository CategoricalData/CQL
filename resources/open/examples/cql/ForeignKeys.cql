typeside Ty = sql

schema University = literal : Ty {
	entities
		Professor Student Department
 	foreign_keys
		worksIn    : Professor -> Department
		majoringIn : Student -> Department	
} 

# The same university as its tables keep it, which is how import_csv and import_jdbc give it:
# attributes only, a professor's department and a student's major written as a department's name.
schema UniversityTables = literal : Ty {
	entities
		Professor Student Department
	attributes
		prof_name prof_dept : Professor -> String
		stu_name stu_major  : Student -> String
		dept_name           : Department -> String
}

instance UniversityOfXTables = literal : UniversityTables {
	generators
		Gauss Church Euler : Professor
		Riemann Turing Kleene : Student
		math cs : Department
	multi_equations
		prof_name -> {Gauss "Gauss", Church "Church", Euler "Euler"}
		prof_dept -> {Gauss "math", Church "cs", Euler "math"}
		stu_name  -> {Riemann "Riemann", Turing "Turing", Kleene "Kleene"}
		stu_major -> {Riemann "math", Turing "cs", Kleene "cs"}
		dept_name -> {math "math", cs "cs"}
}

# foreign_keys makes those columns foreign keys: a row is joined with the row whose columns on the
# right equal its columns on the left. The query goes from UniversityTables to UniversityTables
# with worksIn and majoringIn added.
query AddForeignKeys = foreign_keys UniversityTables {
	worksIn    : Professor -> Department where prof_dept = dept_name
	majoringIn : Student -> Department   where stu_major = dept_name
}

instance UniversityOfXWithKeys = eval AddForeignKeys UniversityOfXTables

# The attributes are dropped in favor of the foreign keys: delta along the mapping from University
# into the schema with both keeps the entities and the foreign keys. From here the example
# proceeds as before.
mapping KeysOnly = literal : University -> schemaOf UniversityOfXWithKeys {
	entity
		Professor -> Professor
	foreign_keys
		worksIn -> worksIn
	entity
		Student -> Student
	foreign_keys
		majoringIn -> majoringIn
	entity
		Department -> Department
}

instance UniversityOfX = delta KeysOnly UniversityOfXWithKeys

schema AdvisorMatches = literal : Ty {
	imports
		University
	entities
		Match
 	foreign_keys
		studentOf : Match -> Student
		professorOf : Match -> Professor
	path_equations
		Match.studentOf.majoringIn = Match.professorOf.worksIn
} 

query findMatches = literal : University -> AdvisorMatches {
 entity
	Department -> {from dept:Department}
entity		
	Professor -> {from prof:Professor foreign_keys worksIn -> {dept -> prof.worksIn}}
entity
	Student -> {from stu:Student foreign_keys majoringIn -> {dept -> stu.majoringIn}}


 # When 
 # 
 #   where p.worksIn = s.majoringIn 
 #   
 # is commented out the query is rejected: 
 #   
 #   Error in query findMatches: 
 #     Target equation v.studentOf.majoringIn = v.professorOf.worksIn not respected: 
 #       transforms to s.majoringIn = p.worksIn, which is not provable in the sub-query for Match.
 #
 entity  Match -> {from p:Professor s:Student 
		     where p.worksIn = s.majoringIn
		     foreign_keys professorOf -> {prof -> p}		
			studentOf -> {stu -> s}
		     } 
	
 # Disabling the equation validator will cause a runtime error when this query is executed:
 # 
 #   Error in instance MatchesForUnivX : Algebra does not satisfy equation  
 #     forall v. v.studentOf.majoringIn = v.professorOf.worksIn 
 #       on ID <Match p:[Euler],s:[Kleene]>
 #
  # options
	#    dont_validate_unsafe=true 

} 

instance MatchesForUnivX = eval findMatches UniversityOfX
