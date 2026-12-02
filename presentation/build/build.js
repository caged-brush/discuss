const path = require("path");
const pptxgen = require("pptxgenjs");
const React = require("react");
const ReactDOMServer = require("react-dom/server");
const sharp = require("sharp");
const fa = require("react-icons/fa");
const SCRIPT = require("./script.js");

const SKILL = path.join(process.env.HOME,
  "Library/Application Support/Claude/local-agent-mode-sessions/skills-plugin/39d29dfd-6416-42d0-abe7-43352ded15c6/922d120d-25e9-469f-bc9c-2af404fd58ff/skills/pptx");
const { applyTheme } = require(path.join(SKILL, "scripts/apply_theme.js"));

const ONLY = process.env.ONLY ? Number(process.env.ONLY) : 0;
const OUT = process.env.OUT || "../Discuss.pptx";
const A = path.resolve(__dirname, "../assets") + "/";

const THEME = {
  name: "Discuss Minimal",
  headFontFace: "Cambria",
  bodyFontFace: "Calibri",
  colors: {
    dk1: "161A19", lt1: "FFFFFF", dk2: "5F6B67", lt2: "F2F6F4",
    accent1: "1F6F5B", accent2: "9FD5C3", accent3: "2E8B73", accent4: "DCEBE5",
    accent5: "B9C4C0", accent6: "7A8A84", hlink: "1F6F5B", folHlink: "5F6B67",
  },
};

const pres = new pptxgen();
pres.layout = "LAYOUT_16x9"; // 10 x 5.625 in
pres.theme = { headFontFace: THEME.headFontFace, bodyFontFace: THEME.bodyFontFace };
pres.title = "Discuss";
pres.author = "Discuss team";
const C = pres.SchemeColor;

// ---------- layouts ----------
const slideNumber = () => ({ x: 9.0, y: 5.2, w: 0.4, h: 0.25, fontSize: 10, color: C.text2, align: "right" });
const titleBox = (x, y, w, h, size) => ({
  placeholder: {
    options: { name: "title", type: "title", x, y, w, h, fontSize: size, bold: true, color: C.text1, align: "left", valign: "top", margin: 0 },
    text: "",
  },
});
pres.defineSlideMaster({ title: "TITLE_SLIDE", background: { color: "FFFFFF" }, objects: [
  titleBox(0.6, 1.5, 5.8, 1.3, 66),
  { placeholder: { options: { name: "subtitle", type: "body", x: 0.6, y: 2.95, w: 5.4, h: 0.9, fontSize: 22, color: C.text2, align: "left", valign: "top", margin: 0 }, text: "" } },
] });
pres.defineSlideMaster({ title: "TEXT_LEFT", background: { color: "FFFFFF" }, slideNumber: slideNumber(), objects: [titleBox(0.6, 0.55, 5.4, 1.3, 36)] });
pres.defineSlideMaster({ title: "TEXT_RIGHT", background: { color: "FFFFFF" }, slideNumber: slideNumber(), objects: [titleBox(4.0, 0.55, 5.4, 1.3, 36)] });
pres.defineSlideMaster({ title: "FULL", background: { color: "FFFFFF" }, slideNumber: slideNumber(), objects: [titleBox(0.6, 0.45, 8.8, 0.8, 36)] });

// ---------- helpers ----------
async function icon(Comp, color) {
  const svg = ReactDOMServer.renderToStaticMarkup(React.createElement(Comp, { color: "#" + color, size: "256" }));
  const png = await sharp(Buffer.from(svg)).png().toBuffer();
  return "image/png;base64," + png.toString("base64");
}
const PH_W = 576, PH_H = 1260;
function phone(slide, file, x, y, h, alt) {
  slide.addImage({ path: A + file, x, y, w: (h * PH_W) / PH_H, h, altText: alt, objectName: "Phone " + file });
}
/** Paragraphs of "Bold lead. muted rest" at 16pt. */
function statements(slide, items, x, y, w, h, size) {
  const runs = [];
  items.forEach(([lead, rest], i) => {
    const last = i === items.length - 1;
    runs.push({ text: lead, options: { bold: true, color: C.text1, paraSpaceAfter: 12 } });
    runs.push({ text: " " + rest, options: { color: C.text2, breakLine: !last } });
  });
  slide.addText(runs, { x, y, w, h, fontSize: size || 16, valign: "top", margin: 0, isTextBox: true, objectName: "Statements" });
}
function caption(slide, text, x, y, w, align) {
  slide.addText(text, { x, y, w, h: 0.3, fontSize: 12, color: C.text2, align: align || "left", margin: 0, valign: "top", isTextBox: true, objectName: "Caption" });
}
function circleIcon(slide, img, x, y, d) {
  slide.addShape(pres.ShapeType.ellipse, { x, y, w: d, h: d, fill: { color: C.accent4 }, line: { color: C.accent4, width: 0 }, objectName: "Icon circle" });
  const p = d * 0.5;
  slide.addImage({ data: img, x: x + (d - p) / 2, y: y + (d - p) / 2, w: p, h: p, altText: "", objectName: "Icon" });
}
function notes(slide, n) {
  const s = SCRIPT.find((e) => e.n === n);
  const text = [`[${s.time}]` + (s.demo ? `  DEMO: ${s.demo}` : "")]
    .concat(s.lines.map(([who, line]) => `${who}: ${line}`)).join("\n\n");
  slide.addNotes(text);
}

(async () => {
  const ic = {
    news: await icon(fa.FaNewspaper, "1F6F5B"), camera: await icon(fa.FaCamera, "1F6F5B"),
    comments: await icon(fa.FaComments, "1F6F5B"), print: await icon(fa.FaPrint, "1F6F5B"),
    users: await icon(fa.FaUserFriends, "1F6F5B"), share: await icon(fa.FaShareAlt, "1F6F5B"),
    sync: await icon(fa.FaSyncAlt, "1F6F5B"), db: await icon(fa.FaDatabase, "1F6F5B"),
    mobile: await icon(fa.FaMobileAlt, "1F6F5B"), shield: await icon(fa.FaLock, "1F6F5B"),
    font: await icon(fa.FaFont, "1F6F5B"), arrow: await icon(fa.FaArrowRight, "7A8A84"),
  };
  let section = "";
  const make = (n, master, sectionTitle) => {
    if (ONLY && ONLY !== n) return null;
    if (sectionTitle !== section) { pres.addSection({ title: sectionTitle }); section = sectionTitle; }
    const slide = pres.addSlide({ masterName: master, sectionTitle });
    notes(slide, n);
    return slide;
  };

  let s;
  // 1 Title
  if ((s = make(1, "TITLE_SLIDE", "Intro"))) {
    s.addText("Discuss", { placeholder: "title" });
    s.addText("Read the news. Talk about it together.", { placeholder: "subtitle" });
    s.addText("An Android app  ·  team demo", { x: 0.6, y: 4.5, w: 5.4, h: 0.3, fontSize: 14, color: C.text2, margin: 0, isTextBox: true, objectName: "Tagline" });
    phone(s, "01_news_phone.png", 6.9, 0.5, 4.6, "News feed screen of the Discuss app");
  }
  // 2 Problem
  if ((s = make(2, "FULL", "Intro"))) {
    s.addText("News is a solitary habit", { placeholder: "title" });
    const cols = [
      [ic.news, "Feeds end at the headline", "You read a story, close it, and nobody you know ever sees it."],
      [ic.print, "Paper can't be shared", "A printed article has no link, so it stays in your hands."],
      [ic.comments, "Chats lose the passage", "The conversation drifts away from the exact sentence you meant."],
    ];
    cols.forEach(([img, head, body], i) => {
      const x = 0.6 + i * 3.0;
      circleIcon(s, img, x, 1.75, 0.8);
      s.addText(head, { x, y: 2.8, w: 2.6, h: 0.7, fontSize: 20, bold: true, color: C.text1, margin: 0, valign: "top", isTextBox: true, objectName: "Problem heading" });
      s.addText(body, { x, y: 3.55, w: 2.6, h: 1.2, fontSize: 16, color: C.text2, margin: 0, valign: "top", isTextBox: true, objectName: "Problem body" });
    });
  }
  // 3 Glance
  if ((s = make(3, "FULL", "Intro"))) {
    s.addText("Discuss at a glance", { placeholder: "title" });
    const shots = [
      ["01_news_phone.png", "News", "A feed that learns your interests", "News feed"],
      ["09_groups_phone.png", "Groups", "Local and synced conversations", "Groups screen"],
      ["11_contacts_phone.png", "Contacts", "Friends you can invite", "Contacts screen"],
    ];
    shots.forEach(([file, name, line, alt], i) => {
      const cx = 1.9 + i * 3.1;
      const h = 3.0, w = (h * PH_W) / PH_H;
      phone(s, file, cx - w / 2, 1.3, h, alt);
      s.addText([{ text: name, options: { bold: true, color: C.text1, fontSize: 18, breakLine: true } }, { text: line, options: { color: C.text2, fontSize: 14 } }],
        { x: cx - 1.35, y: 4.4, w: 2.7, h: 0.85, align: "center", margin: 0, valign: "top", isTextBox: true, objectName: "Screen label" });
    });
  }
  // 4 Sources
  if ((s = make(4, "TEXT_LEFT", "Walkthrough"))) {
    s.addText("A feed that never runs dry", { placeholder: "title" });
    statements(s, [
      ["Six news services.", "One feed."],
      ["Auto mode.", "If one runs out of daily quota, the next takes over."],
      ["Or pin one.", "The Source button picks a single service."],
    ], 0.6, 1.95, 5.3, 1.9);
    const chips = [["NewsAPI", 1.0], ["GNews", 0.9], ["The Guardian", 1.35], ["NewsData.io", 1.3], ["Currents", 1.05], ["TheNewsAPI", 1.3]];
    let cx = 0.6, cy = 4.0;
    chips.forEach(([label, w], i) => {
      if (i === 3) { cx = 0.6; cy = 4.4; }
      s.addText(label, { shape: pres.ShapeType.roundRect, rectRadius: 0.16, x: cx, y: cy, w, h: 0.32, fontSize: 12, color: C.text1, align: "center", valign: "middle", margin: 0, fill: { color: C.background2 }, line: { color: C.background2, width: 0 }, objectName: "Provider chip" });
      cx += w + 0.12;
    });
    caption(s, "Screenshot shows one key configured.", 0.6, 4.85, 5.3);
    phone(s, "02_source_switcher_phone.png", 6.9, 0.5, 4.6, "News source picker dialog");
  }
  // 5 Reader
  if ((s = make(5, "TEXT_RIGHT", "Walkthrough"))) {
    s.addText("Read it, then teach the feed", { placeholder: "title" });
    phone(s, "03_article_phone.png", 0.9, 0.5, 4.6, "Article reader with Interested and Not interested buttons");
    statements(s, [
      ["Read in the app.", "Stories open inside Discuss."],
      ["Tell it what you like.", "Interested or Not interested, right under the headline."],
      ["Pick your topics.", "Chips like Technology and Health shape the ranking."],
    ], 4.0, 1.95, 5.4, 3.0);
  }
  // 6 Scan
  if ((s = make(6, "FULL", "Walkthrough"))) {
    s.addText("From printed page to text", { placeholder: "title" });
    s.addImage({ path: A + "printed_page.png", x: 0.6, y: 1.55, w: 2.7, h: 2.7, altText: "Photo of a printed page of a story", objectName: "Printed page" });
    caption(s, "A printed page", 0.6, 4.35, 2.7);
    s.addImage({ data: ic.arrow, x: 3.55, y: 2.65, w: 0.5, h: 0.5, altText: "", objectName: "Arrow" });
    phone(s, "05_scan_ocr_phone.png", 4.3, 1.4, 3.7, "Scan screen showing the extracted text");
    caption(s, "Text read on the phone", 4.3, 5.15, 2.0);
    statements(s, [
      ["On the phone.", "ML Kit reads the text. No server."],
      ["Yours to fix.", "Edit the title and text before sharing."],
    ], 6.55, 1.9, 2.85, 2.6, 16);
  }
  // 7 Share
  if ((s = make(7, "FULL", "Walkthrough"))) {
    s.addText("Share to a group in two taps", { placeholder: "title" });
    phone(s, "06_share_picker_phone.png", 0.6, 1.4, 3.7, "Share to group picker listing local and synced groups");
    caption(s, "In the group chat", 3.0, 1.45, 3.0);
    s.addImage({ path: A + "chat_card.png", x: 3.0, y: 1.85, w: 5.6, h: 2.52, altText: "A shared article card in the group chat", objectName: "Chat card" });
    statements(s, [
      ["The article arrives as a card.", "Who shared it, the title, a preview, and a prompt to read."],
    ], 3.0, 4.5, 6.4, 0.7, 16);
  }
  // 8 Annotate
  if ((s = make(8, "TEXT_LEFT", "Walkthrough"))) {
    s.addText("Read together, passage by passage", { placeholder: "title" });
    statements(s, [
      ["Same text for everyone.", "Tap the card to open the full article."],
      ["Select and annotate.", "Press and hold a passage, then tap Annotate."],
      ["One thread per passage.", "Replies stay attached to the sentence."],
    ], 0.6, 2.05, 5.4, 3.0);
    phone(s, "07_shared_article_annotate_phone.png", 6.9, 0.5, 4.6, "Shared article text in the group");
  }
  // 9 Groups
  if ((s = make(9, "TEXT_RIGHT", "Walkthrough"))) {
    s.addText("Groups built from your friends", { placeholder: "title" });
    phone(s, "10_new_group_friends_phone.png", 0.9, 0.5, 4.6, "New synced group dialog with a contact to tick");
    statements(s, [
      ["Tick your friends.", "Name the group and invite contacts in one dialog."],
      ["Invite later.", "Invite member adds more people any time."],
      ["Local groups work too.", "Sharing a scan mirrors them to a synced group."],
    ], 4.0, 1.95, 5.4, 3.0);
  }
  // 10 Under the hood
  if ((s = make(10, "FULL", "Wrap-up"))) {
    s.addText("Under the hood", { placeholder: "title" });
    const cards = [
      [ic.mobile, "Android", "Java, Material design"],
      [ic.shield, "Firebase Auth", "Sign-in for every account"],
      [ic.sync, "Realtime Database", "Synced groups and chat"],
      [ic.db, "SQLite", "Local accounts and groups"],
      [ic.font, "ML Kit", "On-device text recognition"],
      [ic.news, "News hub", "Six services, auto fallback"],
    ];
    cards.forEach(([img, head, body], i) => {
      const x = 0.6 + (i % 3) * 3.0, y = 1.45 + Math.floor(i / 3) * 1.55;
      s.addShape(pres.ShapeType.roundRect, { x, y, w: 2.8, h: 1.35, rectRadius: 0.12, fill: { color: C.background2 }, line: { color: C.background2, width: 0 }, objectName: "Card" });
      circleIcon(s, img, x + 0.2, y + 0.2, 0.5);
      s.addText(head, { x: x + 0.85, y: y + 0.2, w: 1.85, h: 0.5, fontSize: 16, bold: true, color: C.text1, margin: 0, valign: "middle", isTextBox: true, objectName: "Card heading" });
      s.addText(body, { x: x + 0.2, y: y + 0.82, w: 2.45, h: 0.45, fontSize: 14, color: C.text2, margin: 0, valign: "top", isTextBox: true, objectName: "Card body" });
    });
    s.addText([{ text: "Next: ", options: { bold: true, color: C.text1 } }, { text: "AI summaries of the day's headlines. Built, not yet in the app.", options: { color: C.text2 } }],
      { x: 0.6, y: 4.65, w: 8.8, h: 0.35, fontSize: 14, margin: 0, valign: "top", isTextBox: true, objectName: "Next" });
  }
  // 11 Closing
  if ((s = make(11, "FULL", "Wrap-up"))) {
    s.addText("Read. Scan. Share. Discuss.", { placeholder: "title" });
    const steps = [[ic.news, "Read"], [ic.camera, "Scan"], [ic.share, "Share"], [ic.comments, "Discuss"]];
    steps.forEach(([img, label], i) => {
      const x = 0.6 + i * 2.25;
      circleIcon(s, img, x, 2.0, 0.9);
      s.addText(label, { x: x + 1.0, y: 2.0, w: 0.95, h: 0.9, fontSize: 18, bold: true, color: C.text1, margin: 0, valign: "middle", isTextBox: true, objectName: "Step label" });
    });
    s.addText("Questions?", { x: 0.6, y: 3.7, w: 8.8, h: 0.8, fontSize: 32, bold: true, color: C.text1, margin: 0, valign: "top", isTextBox: true, objectName: "Questions" });
  }

  await pres.writeFile({ fileName: OUT });
  await applyTheme(OUT, THEME);
  console.log("wrote", OUT);
})();
