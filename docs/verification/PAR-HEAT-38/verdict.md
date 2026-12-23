# PAR-HEAT-38: partial (band PASS, bubbles not verified)
HEAD d2c3142, Paper 1.21.11 headless server + vanilla 1.21.11 client, 2026-12-23.
- Water fills the pot from a bucket (survival, the bucket empties): PASS.
- The fluid band shows the water's colour over the pot (r6-01.png): PASS, after PAR-HEAT-39 added the band (it was missing before).
- Bubble strip changes rows while boiling: NOT VERIFIED. The headless client could not light the pot (firestarter held 5 s), with vanilla or TFC logs in; unit tests cover the frames only.
