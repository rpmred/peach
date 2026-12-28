import PeachAgent

let page = PageContext()
precondition(page.observe(json: """
    {"version":1,"id":"a","kind":"live","headings":[{"ref":"h","text":"Heading"}],"capabilities":["scrollToHeading"]}
    """))
precondition(page.checkHeading(id: "a", ref: "h") == "ready")
page.invalidate()
precondition(page.checkHeading(id: "a", ref: "h") == "stale")
