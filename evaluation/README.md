# Phase 14 - Evaluation pilot
Windows: open PowerShell in evaluation. Requires Python 3.10+ and JDK 21 on PATH (javac, java). No third-party Python packages.

```
python generate.py
python verify_oracles.py
python evaluate.py
```
Optional Gemini experiment: set GEMINI_API_KEY in the current process, then `python evaluate.py --gemini --limit 5`. Use a supported model via --model. Do not commit keys. This calls Gemini directly, not the running Spring service; the prompt is an adapted evaluation prompt, not an exact V13 replay. One response is shared by LLM_ONLY and HYBRID to control variation. A full run makes 240 requests; check provider quota/cost first. Outputs append to ai_outputs.jsonl; predictions and metrics overwrite. Archive each run separately. No generated AI code is executed. Inspect outputs manually for finding accuracy, compliance and candidate test quality; automated metrics currently cover risk only.

Dataset: 300 synthetic Java micro-cases, eight templates with parameter variants, 60 development and 240 test. No real GitHub PRs. Split is within template, so not an independent generalization test. Labels are author-defined severity assumptions, not independent expert labels. Oracle validation compiles and executes trusted authored examples only. Security cases are toy role checks, not real vulnerability samples. No JML formal verification. Risk scoring uses the exact V13 Java domain class copied into java/, with an experimental fixed policy (size .2, criticality .3, testGap .2, llm .3; thresholds 30/60/85). Feature values follow V13 worker logic for these complete single-file diffs with no changed test. No calibration performed. Baseline results are real for this synthetic benchmark only. Do not claim production performance or superiority of Hybrid. For final thesis collect licensed real PRs, group split by repository/template, independent double annotation, adjudication, repeated runs and full backend integration. MAE is ordinal class error, not continuous risk score error.
