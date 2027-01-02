"""Shows `a\\|b` in a table cell as a|b: GitHub drops that backslash, the site's Markdown keeps it in code."""
import re

CELL = re.compile(r"<td\b.*?</td>", re.DOTALL)
CODE = re.compile(r"<code\b.*?</code>", re.DOTALL)


def on_page_content(html, page, config, files):
    return CELL.sub(lambda cell: CODE.sub(lambda code: code.group().replace("\\|", "|"), cell.group()), html)
