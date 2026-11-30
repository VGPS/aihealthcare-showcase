package com.wgblackmon.aihealthcare.domain.model;

/**
 * Categorizes the type of a primary ROI evidence source.
 *
 * <p>Used by the curated ROI Evidence Store to classify sources by their
 * origin and methodology, which feeds into the reliability tier weighting
 * when comparing claims across different evidence levels.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public enum RoiSourceType {

    /** Large-scale survey of healthcare executives or leaders (e.g. Bain/Bessemer, Vizient). */
    SURVEY,

    /** Independent evaluation body not affiliated with a vendor (e.g. Peterson Health Technology Institute). */
    INDEPENDENT,

    /** Government data or filings (e.g. ONC/ASTP, SEC EDGAR). */
    GOVERNMENT,

    /** Vendor-authored content, case studies, or marketing material. */
    VENDOR,

    /** Journalism citing a primary source (e.g. Becker's, Healthcare Dive). */
    JOURNALISM,

    /** Peer-reviewed journal article or index (e.g. NEJM AI, PubMed). */
    PEER_REVIEWED,

    /** Venture capital or investment research (e.g. Rock Health, Menlo Ventures). */
    VC_RESEARCH,

    /** Industry research organization (e.g. KLAS Research, HFMA). */
    INDUSTRY_RESEARCH
}
