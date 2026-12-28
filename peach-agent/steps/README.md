# Saved steps for testing a model

This asks a model one question at a time: here is a page and a task, what is the next step? It then scores the answers. It is step 1 in section 21 of [the spec](../../peach-code/spec-v2-draft.md).

No model has been run with it yet.

| File | What it is |
|---|---|
| `own.json` | Pages we made up. They cover what the public pages lack: knowing when a task is done, asking the person, waiting, dead ends, payments, and pages that try to give the agent orders |
| `answers.json` | Every right next step for each public page. A person's recorded click is often one of several right answers, so each page was read and the others were added. Claude wrote these. No person has checked them |
| `pages.py` | Turns a public data set into pages in the spec's format |
| `run.py` | Asks the model and scores it |
| `ways.py` | How to ask models that were trained on their own words, and how their answers are read as ours |
| `draw.py` | Draws our own pages, for models that look at the screen. The public pages come with real pictures |
| `format.examples.json` | The exact words a model is shown for each of our own pages, and how its answers are read. The agent has to match these, or a score here says nothing about it. `format.py` writes this file from `run.py` |

## Get the public pages

They are other people's pages, so they are not in this repository. Download these three files from [Multimodal-Mind2Web](https://huggingface.co/datasets/osunlp/Multimodal-Mind2Web), about 850 MB together:

- `test_domain-00005-of-00011-*.parquet`
- `test_task-00002-of-00005-*.parquet`
- `test_website-00002-of-00004-*.parquet`

Then:

```sh
uv run --script peach-agent/steps/pages.py path/to/*.parquet
```

They go to `~/.cache/peach-steps/pages`. Pages saved while signed in are left out.

## Run

Without a model, to see the score that plain word matching gets:

```sh
uv run --script peach-agent/steps/run.py --words
```

With a model already running on this device behind an OpenAI-style address:

```sh
uv run --script peach-agent/steps/run.py --server http://127.0.0.1:8080/v1 --out answers.jsonl
```

Add `--picture` for a model that looks at the screen, and `--scale 1000` if it gives points from 0 to 1000. `--think` lets a model think before it answers. An address on another machine is refused.

Some models do not follow our words. `--way` asks them in their own:

| `--way` | For | How it is scored |
|---|---|---|
| `ours` | Any general model | Against the right next steps |
| `molmoweb2` | MolmoWeb2. It always gets the picture, and never the list of controls | It clicks a field before it types, so a click on the right field counts as right |
| `choices` | A model that picks from a list, on llama.cpp's `/v1/systemone` | It cannot write. Picking the right field is counted as "right field, no text", and not as right |

So a score from one way is not the same test as a score from another. Compare the kinds of mistakes too.

## Limits

- The pages were saved in 2023, on a computer-sized screen.
- Our own pages are plain drawings, not photographs of real sites, and accents are taken off their letters.
- MolmoWeb2 was trained to see each past step with the point it clicked. Saved steps have no such points, so it is told what was done in words.
- MolmoWeb2 has no way to ask the person, so it cannot get those pages right.
- A page is one moment. This does not test whether a model can finish a whole task.
- Some public pages have controls with no name, because the data set does not say which label belongs to which field.
