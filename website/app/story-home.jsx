import { sweep } from "./mark";
import s from "./page.module.css";
import { download, license, repo, softwareApplication } from "./site-metadata";
import { demoRatio } from "./generated/SwipeGap-core-analytics.mjs";
import { edition } from "./story-edition";

function Brand() {
  return (
    <a className={s.brand} href="#top">
      <svg width="30" height="30" viewBox="0 0 64 64" aria-hidden="true">
        <rect width="64" height="64" rx="15" fill="#1e2226" />
        <path d={sweep} fill="#50e4bc" />
        <path d={sweep} fill="#f7fffc" transform="rotate(180 32 32)" />
      </svg>
      <span>SwipeGap</span>
    </a>
  );
}

function DownloadIcon() {
  return (
    <svg
      width="17"
      height="17"
      viewBox="0 0 20 20"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.9"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M10 2v11m-4.5-4.5L10 13l4.5-4.5M3 15.5v1.5h14v-1.5" />
    </svg>
  );
}

function CheckIcon() {
  return (
    <svg
      width="14"
      height="14"
      viewBox="0 0 16 16"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <circle cx="8" cy="8" r="6.5" opacity="0.35" />
      <path d="M5.2 8.2 7.2 10.2 11 6.2" />
    </svg>
  );
}

function ShieldIcon() {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 20 20"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.75"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M10 2.5 16.5 5v4.6c0 4.2-2.7 6.8-6.5 8-3.8-1.2-6.5-3.8-6.5-8V5L10 2.5Z" />
      <path d="M7.5 10.2 9.3 12l3.4-3.6" />
    </svg>
  );
}

function HeroPhone({ demo, badges }) {
  return (
    <div className={s.phoneStage}>
      <div className={s.floatBadgeTop} aria-hidden="true">
        <span className={s.badgeDotMint} />
        <span>{badges.top}</span>
      </div>

      <div className={s.phoneFrame}>
        <div className={s.phoneStatus} aria-hidden="true">
          <span>9:00</span>
          <span className={s.phoneNotch} />
          <span className={s.phoneSignals}>
            <i />
            <i />
            <i />
          </span>
        </div>

        <div className={s.phoneScreen}>
          <fieldset className={s.phoneDemo} data-request-demo="">
            <legend className={s.srOnly}>{demo.choose}</legend>
            <div className={s.demoHeader}>
              <strong>{demo.header}</strong>
              <span className={s.demoLiveDot} aria-hidden="true" />
            </div>

            <div className={s.demoMetric}>
              <span>{demo.gapLabel}</span>
              <span className={s.demoMetricSep}>·</span>
              <span className={s.demoRatioWrap}>
                {demo.ratioLabel}{" "}
                {[5, 10, 15].map((m) => (
                  <b key={m} data-demo-ratio={m}>
                    {demoRatio(80, m).toFixed(1)}×
                  </b>
                ))}
              </span>
            </div>

            <p className={s.demoQuestion}>{demo.question}</p>

            <div className={s.demoTags} aria-hidden="true">
              {demo.tags.map((tag, i) => (
                <span key={tag} className={i === 0 ? s.demoTagActive : s.demoTag}>
                  {tag}
                </span>
              ))}
            </div>

            <div className={s.demoDurations}>
              {[5, 10, 15].map((m) => (
                <label key={m} className={s.demoOption}>
                  <input
                    type="radio"
                    name="example-duration"
                    value={m}
                    defaultChecked={m === 10}
                    aria-label={`${m} ${demo.unit}, ${demo.until} 09:${String(m).padStart(2, "0")}`}
                  />
                  <span>
                    {m} {demo.unit}
                  </span>
                </label>
              ))}
            </div>

            <div className={s.demoReceipt}>
              <span>{demo.until}</span>
              {[5, 10, 15].map((m) => (
                <strong key={m} data-demo-result={m}>
                  09:{String(m).padStart(2, "0")}
                </strong>
              ))}
            </div>

            <div className={s.demoMockBtn} aria-hidden="true">
              {[5, 10, 15].map((m) => (
                <span key={m} data-demo-cta={m}>
                  {demo.ctaPrefix} {m} {demo.ctaSuffix}
                </span>
              ))}
            </div>
          </fieldset>
          <p className={s.demoHint}>{demo.note}</p>
        </div>
      </div>

      <div className={s.floatBadgeBottom} aria-hidden="true">
        <ShieldIcon />
        <span>{badges.bottom}</span>
      </div>
    </div>
  );
}

export default function StoryHome({ copy: c }) {
  const e = edition[c.lang];
  const privacy = `${repo}/blob/main/${c.privacyFile}`;
  const guide = `${repo}/blob/main/${c.guideFile}`;

  return (
    <main id="top" className={s.site}>
      <script
        type="application/ld+json"
        dangerouslySetInnerHTML={{
          __html: JSON.stringify(softwareApplication(c)).replace(/</g, "\\u003c"),
        }}
      />
      <a className={s.skip} href="#introduction">
        {e.skip}
      </a>

      <header className={s.header}>
        <Brand />
        <nav className={s.nav} aria-label={c.lang === "en" ? "Main navigation" : "主导航"}>
          <a href="#features">{c.nav[0]}</a>
          <a href="#compare">{c.nav[1]}</a>
          <a href="#faq">{c.nav[2]}</a>
          <a href="./start/">{e.guide}</a>
        </nav>
        <div className={s.headerLinks}>
          <a className={s.langSwitch} href={c.switchHref} hrefLang={c.switchLang} lang={c.switchLang}>
            {c.switchLabel}
          </a>
          <a className={s.githubLink} href={repo}>
            GitHub ↗
          </a>
          <a className={s.headerCta} href={download}>
            {c.downloadShort}
          </a>
        </div>
      </header>

      <section id="introduction" className={s.hero}>
        <div className={s.heroCopy}>
          <p className={s.eyebrow}>
            <span className={s.eyebrowDot} aria-hidden="true" />
            {c.eyebrow}
          </p>
          <h1>
            {c.headline[0]}
            <br />
            <span className={s.accentText}>
              {c.headline[1]}
              {c.punctuation}
            </span>
          </h1>
          <p className={s.intro}>{c.intro}</p>
          <div className={s.actions}>
            <a className={s.btnPrimary} href={download}>
              <DownloadIcon />
              <span>{c.download}</span>
            </a>
            <a className={s.btnSecondary} href={repo}>
              {e.github} ↗
            </a>
          </div>
          <div className={s.trust}>
            <a href={license}>
              <CheckIcon />
              <span>{e.trust[0]}</span>
            </a>
            <a href={privacy}>
              <CheckIcon />
              <span>{e.trust[1]}</span>
            </a>
            <span>
              <CheckIcon />
              <span>{e.trust[2]}</span>
            </span>
          </div>
        </div>

        <HeroPhone demo={e.demo} badges={e.heroBadges} />
      </section>

      <section id="features" className={s.bentoSection} aria-labelledby="features-heading">
        <div className={s.sectionHead}>
          <p className={s.kicker}>{e.bento.kicker}</p>
          <h2 id="features-heading" className={s.sectionTitle}>
            {c.featureHeading}
          </h2>
        </div>

        <div className={s.bentoGrid}>
          <article className={`${s.bentoCard} ${s.bentoFeed}`}>
            <div className={s.cardText}>
              <h2>{c.examples[0][0]}</h2>
              <p>{c.examples[0][1]}</p>
            </div>
            <div className={s.feedVisual} aria-hidden="true">
              <div className={s.feedPaneKeep}>
                <span className={s.paneBadgeMint}>✓ {e.bento.feed.keep}</span>
                <div className={s.skeletonRow} />
                <div className={s.skeletonRowShort} />
              </div>
              <div className={s.feedPaneBlock}>
                <span className={s.paneBadgeAmber}>▶ {e.bento.feed.block}</span>
                <div className={s.feedPlayIcon}>▶</div>
                <span className={s.paneExitTag}>{e.bento.feed.action}</span>
              </div>
            </div>
            <ul className={s.appChipList}>
              {e.bento.feed.apps.map((appName) => (
                <li key={appName}>{appName}</li>
              ))}
            </ul>
          </article>

          <article className={`${s.bentoCard} ${s.bentoRhythm}`}>
            <div className={s.cardText}>
              <h2>{c.examples[1][0]}</h2>
              <p>{c.examples[1][1]}</p>
            </div>
            <div className={s.rhythmVisual} aria-hidden="true">
              <div className={s.chartChips}>
                {e.bento.rhythm.chips.map((chip, i) => (
                  <span key={chip} className={i === 0 ? s.chipMint : s.chipMuted}>
                    {chip}
                  </span>
                ))}
              </div>
              <svg className={s.rhythmChart} viewBox="0 0 220 84" fill="none">
                <defs>
                  <linearGradient id="barGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#50e4bc" stopOpacity="0.9" />
                    <stop offset="100%" stopColor="#50e4bc" stopOpacity="0.14" />
                  </linearGradient>
                </defs>
                <rect x="12" y="54" width="18" height="24" rx="4" fill="url(#barGrad)" />
                <rect x="44" y="42" width="18" height="36" rx="4" fill="url(#barGrad)" />
                <rect x="76" y="48" width="18" height="30" rx="4" fill="url(#barGrad)" />
                <rect x="108" y="34" width="18" height="44" rx="4" fill="url(#barGrad)" />
                <rect x="140" y="26" width="18" height="52" rx="4" fill="url(#barGrad)" />
                <rect x="172" y="16" width="18" height="62" rx="4" fill="url(#barGrad)" />
                <path
                  d="M20 46 C55 32, 85 44, 118 26 C146 14, 170 20, 198 8"
                  stroke="#50e4bc"
                  strokeWidth="2.5"
                  strokeLinecap="round"
                />
                <circle cx="198" cy="8" r="4" fill="#50e4bc" />
              </svg>
              <p className={s.rhythmMetric}>{e.bento.rhythm.metric}</p>
            </div>
          </article>

          <article className={`${s.bentoCard} ${s.bentoGuard}`}>
            <div className={s.cardText}>
              <div className={s.guardTitleRow}>
                <h2>{c.examples[2][0]}</h2>
                <span className={s.guardShieldBadge} aria-hidden="true">
                  <ShieldIcon />
                </span>
              </div>
              <p>{c.examples[2][1]}</p>
            </div>
            <ul className={s.guardList}>
              {e.bento.guard.items.map(([label, state]) => (
                <li key={label}>
                  <span>{label}</span>
                  <b>{state}</b>
                </li>
              ))}
            </ul>
          </article>

          <article className={`${s.bentoCard} ${s.bentoFocus}`}>
            <div className={s.cardText}>
              <h2>{c.examples[3][0]}</h2>
              <p>{c.examples[3][1]}</p>
            </div>
            <div className={s.focusVisual}>
              <div className={s.focusTimeRow}>
                <time>{e.bento.focus.window}</time>
                <span className={s.focusTrack} aria-hidden="true" />
              </div>
              <div className={s.focusMeta}>
                <span>{e.bento.focus.allowedLabel}</span>
                <strong>{e.bento.focus.allowedApps}</strong>
              </div>
              <p className={s.focusNote}>{e.bento.focus.blockedNote}</p>
            </div>
          </article>
        </div>
      </section>

      <section id="compare" className={s.compareSection} aria-labelledby="compare-heading">
        <div className={s.sectionHead}>
          <p className={s.kicker}>{e.compare.kicker}</p>
          <h2 id="compare-heading" className={s.sectionTitle}>
            {e.compare.heading}
          </h2>
        </div>
        <div className={s.compareWrap}>
          <table className={s.compareTable}>
            <thead>
              <tr>
                {e.compare.cols.map((col, idx) => (
                  <th key={col} scope="col" className={idx === 3 ? s.colHighlight : undefined}>
                    {col}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {e.compare.rows.map((row) => (
                <tr key={row[0]}>
                  <th scope="row">{row[0]}</th>
                  <td>{row[1]}</td>
                  <td>{row[2]}</td>
                  <td className={s.colHighlight}>{row[3]}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section id="guide" className={s.guideSection} aria-labelledby="guide-heading">
        <div className={s.guideHead}>
          <div>
            <p className={s.kicker}>{e.resources.kicker}</p>
            <h2 id="guide-heading" className={s.sectionTitle}>
              {e.resources.heading}
            </h2>
          </div>
          <p className={s.guideIntro}>{e.resources.intro}</p>
        </div>
        <div className={s.guideGrid}>
          {e.resources.links.map(([num, title, body, href]) => (
            <a key={num} href={href} className={s.guideCard}>
              <small>
                <span>{num}</span>
                <span aria-hidden="true">↗</span>
              </small>
              <h3>{title}</h3>
              <p>{body}</p>
            </a>
          ))}
        </div>
      </section>

      <section id="faq" className={s.faq} aria-labelledby="faq-heading">
        <div>
          <p className={s.kicker}>FAQ</p>
          <h2 id="faq-heading" className={s.sectionTitle}>
            {c.faqHeading}
          </h2>
        </div>
        <div className={s.faqList}>
          {c.faq.map(([q, body], i) => (
            <details key={q} open={i === 0}>
              <summary>{q}</summary>
              <p>
                {body}
                {i === 0 && (
                  <>
                    {" "}
                    <a href={download}>GitHub Releases ↗</a>
                  </>
                )}
                {i === 1 && (
                  <>
                    {" "}
                    <a href={guide}>{c.guideLabel} ↗</a>
                  </>
                )}
                {i === 2 && (
                  <>
                    {" "}
                    <a href={privacy}>{c.privacyLabel} ↗</a>
                  </>
                )}
              </p>
            </details>
          ))}
        </div>
      </section>

      <section id="download" className={s.ctaBanner} aria-labelledby="download-heading">
        <p className={s.ctaEyebrow}>{c.downloadEyebrow}</p>
        <h2 id="download-heading">{c.downloadTitle}</h2>
        <p className={s.ctaText}>{c.downloadText}</p>
        <div className={s.ctaActions}>
          <a className={s.btnPrimary} href={download}>
            <DownloadIcon />
            <span>{c.download}</span>
          </a>
          <a className={s.btnSecondary} href="./start/">
            {e.guide} →
          </a>
        </div>
      </section>

      <footer className={s.footer}>
        <div className={s.footerBrand}>
          <Brand />
          <p>{e.footerMeta}</p>
        </div>
        <div className={s.footerLinks}>
          <a href={repo}>{e.source} ↗</a>
          <a href={`${repo}/releases`}>{e.releases} ↗</a>
          <a href={`${repo}/blob/main/${c.supportFile}`}>{e.report} ↗</a>
          <a href={privacy}>{c.privacyLabel} ↗</a>
          <a href={license}>GPL-3.0 ↗</a>
        </div>
      </footer>
    </main>
  );
}
