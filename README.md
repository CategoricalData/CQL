Categorical Query Language
====

The Categorical Query Language IDE provides a reference implementation of 
David Spivak's functorial data migration and associated constructions.
Its designed is detailed <a href="https://arxiv.org/abs/1503.03571">here</a>.
For more information, please see:
- <a href="http://categoricaldata.net" target="_blank">Community page</a>

Build and installation
----------------------

### Pre-built Binary

[Github Releases](https://github.com/CategoricalData/CQL/releases)

### Eclipse

Quick build guide:
- create a new java project
- add the src folder as a source folder
- add resources/open as a separate source folder
- add lib/* to the classpath as external jar files
- run catdata.ide.IDE as the main class

[Detailed Build Guide](https://github.com/CategoricalData/CQL/wiki/detailed-Eclipse-build-instructions)

Related projects:
--------------

- [Archived FQL code](https://github.com/CategoricalData/FQL)
- [CatCoLab](https://github.com/ToposInstitute/CatColab)
- [AlgebraicJulia](https://www.algebraicjulia.org)
- [CQL in Haskell](https://github.com/statebox/cql)

File imports
------------

A CQL program can include definitions from another file with the top-level
`imports` directive:

```cql
imports "common.cql"
```

`imports` may appear at any top-level position. Its file is read recursively, and
the imported definitions are available from the position of the directive
onward. Each file can be imported only once. A relative path, including a bare
file name, is resolved against the current working directory; an absolute path
is used as-is. Missing files, duplicate imports, and import cycles are reported
as errors. Options from imported files are merged, and conflicting option values
are reported as errors.

AI Use Policy:
--------------
Useful AI-generated contributions (issues or pull requests etc) are welcomed, but AI use must be disclosed
so that a maintainer can make a decision about human review for every AI-generated contribution.  The human 
users of AI bear all responsibility for generated content (such as ensuring license compliance).  New issues
that are given the AI-friendly tag must also be given the needs-human-review tag.

License
-------

### Categorical Data IDE

Copyright (c) 2015+ Conexus AI, Inc.  All rights reserved.

BSD 3 license for non-commercial use and exploratory/evaluative commercial use; contact us for other licenses.
https://opensource.org/license/bsd-3-clause

Contains binary distributions of the jars listed in [THIRD_PARTY.md](THIRD_PARTY.md). That
inventory is generated from `lib/` and records the license metadata found in each jar manifest;
see the note there about entries without a manifest license.

And a source distribution of

EASIK (BSD)
