# Module 3: Register — requirements review

Record of the product owner's review of the Register requirements, in the form of the earlier modules' reviews: the challenge in the reviewer's words, the analyst's response, and what changed.

## R1. No hand-kept register for January

Q1 proposed building the hand-kept register in the document repository before 1 January 2027 (JSON per register plus an allocation script), because this application has no production deployment planned by then.

> Still 20 days away, and if you observe this repo activity, we're not that busy that we issue SK everyday. Plenty of time for the development to catch up

**Response.** The repository's history supports this. The archive holds 62 decrees over three years (`registri/arsip-sk-lama.json`), about one every two to three weeks, so the first weeks of 2027 will see a handful of numbered documents. A separate allocation tool would be built, used for a few weeks, and then retired, while the risk it covers is small at this volume.

**Changed.** Q1 is decided: no hand-kept register tool. This application becomes the register from the first deployment that includes this module. A document set before then is numbered in sequence by hand and written down at once in a list with the fields of REG-12, which the application imports (REG-51) so the sequence continues without a gap or duplicate. The build order notes that this module brings the first production deployment forward: it is the first module whose users cannot wait for the governance core release.

**Lesson.** A deadline in the build order was stated as a date, but its weight depends on volume: how many documents fall due before the system exists. The analyst proposed a bridge from the date alone; the reviewer answered with the volume. Ask "how many, how often" before building a stopgap.
