package pe.animetv;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static pe.animetv.Models.*;

/** Builds poster and landscape cards, including badges, scores and artwork metadata resolution. */
final class AnimeCards {
    private final MainActivity host;
    private final Map<String,List<TextView[]>> pendingTags=new HashMap<>();
    private final Set<String> typeRequests=new HashSet<>();
    private final Map<TextView,Runnable> metaReveal=new HashMap<>();
    private final Map<FrameLayout,Runnable> posterReveal=new IdentityHashMap<>();
    AnimeCards(MainActivity host){this.host=host;}
    View portrait(Anime anime,String subtitle,Runnable action){
        if(!anime.status().isBlank())host.store.status(anime.url(),anime.status());
        FrameLayout card=new TvUi.PosterCard(host);card.setPadding(host.dp(5),host.dp(5),host.dp(5),host.dp(5));TvUi.focus(card);GradientDrawable cardIdle=TvUi.background(host,0xE0141B26,0x22FFFFFF);cardIdle.setCornerRadius(host.dp(18));card.setBackground(cardIdle);card.setContentDescription(anime.title());card.setTag(anime.url());
        card.setOnFocusChangeListener((v,focused)->{TvUi.refreshFocus(v);if(focused)host.prefetchNeighbors(v,host.dp(180));});
        String sourceId=Sources.forUrl(anime.url(),host.source,host.adultMode).id();boolean horizontalRecent=(sourceId.equals("latanime")&&anime.image().contains("/thumbs/portada/"))||(sourceId.equals("animelatinohd")&&(anime.image().isBlank()||anime.image().contains("/w780/")));String knownPoster=host.store.poster(anime.url());
        final String initialPoster=!knownPoster.isBlank()?knownPoster:horizontalRecent?"":anime.image();
        final boolean[] posterReady={initialPoster.isBlank()},metaReady={false},revealed={false};
        View posterView=host.poster(initialPoster);posterView.setTag("card-poster");posterView.setAlpha(0f);card.addView(posterView,new FrameLayout.LayoutParams(-1,-1));
        View fade=new View(host);fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00080B11,0xB3080B11,0xF5080B11}));fade.setAlpha(0f);FrameLayout.LayoutParams fadeSize=new FrameLayout.LayoutParams(-1,host.dp(134),Gravity.BOTTOM);card.addView(fade,fadeSize);
        LinearLayout topRow=host.row();topRow.setGravity(Gravity.TOP);topRow.setAlpha(0f);
        LinearLayout favoriteBadge=new LinearLayout(host);favoriteBadge.setTag("catalog-favorite");favoriteBadge.setGravity(Gravity.CENTER);GradientDrawable favoriteBg=TvUi.background(host,0xCC0A0E16,0x66FF7A90);favoriteBg.setCornerRadius(host.dp(8));favoriteBadge.setBackground(favoriteBg);favoriteBadge.setPadding(host.dp(6),host.dp(4),host.dp(6),host.dp(4));favoriteBadge.setMinimumHeight(host.dp(20));TvUi.Icon favoriteIcon=new TvUi.Icon(host,"heart-filled");favoriteIcon.tint(0xFFFF6B81);favoriteBadge.addView(favoriteIcon,new LinearLayout.LayoutParams(host.dp(13),host.dp(13)));favoriteBadge.setVisibility(View.GONE);favoriteBadge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);topRow.addView(favoriteBadge,new LinearLayout.LayoutParams(-2,-2));
        View headerGap=new View(host);topRow.addView(headerGap,new LinearLayout.LayoutParams(host.dp(4),1,1));
        LinearLayout tags=host.column();tags.setGravity(Gravity.END);tags.setVisibility(View.INVISIBLE);TextView state=cardTag(host.store.status(anime.url()),0xCC236B50);state.setTag("status");updateTag(state,host.store.status(anime.url()));tags.addView(state,new LinearLayout.LayoutParams(-2,-2));TextView type=cardTag(anime.type().isBlank()?host.store.type(anime.url()):anime.type(),0xCC28303D);LinearLayout.LayoutParams typeSize=new LinearLayout.LayoutParams(-2,-2);typeSize.topMargin=host.dp(3);type.setTag("type");tags.addView(type,typeSize);topRow.addView(tags,new LinearLayout.LayoutParams(-2,-2));
        FrameLayout.LayoutParams topRowPos=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);topRowPos.setMargins(host.dp(5),host.dp(5),host.dp(5),0);card.addView(topRow,topRowPos);
        boolean hasCaption=subtitle!=null&&!subtitle.isBlank();
        TextView label=host.text(anime.title(),15);label.setTypeface(null,android.graphics.Typeface.BOLD);label.setMaxLines(2);label.setEllipsize(android.text.TextUtils.TruncateAt.END);label.setPadding(host.dp(9),host.dp(6),host.dp(9),host.dp(hasCaption?25:11));label.setLineSpacing(host.dp(1),1f);label.setTag("card-title");label.setAlpha(0f);card.addView(label,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        TextView caption=null;
        if(hasCaption){caption=host.text(subtitle,12);caption.setTypeface(null,android.graphics.Typeface.BOLD);caption.setTextColor(TvUi.ACCENT2);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);caption.setPadding(host.dp(9),0,host.dp(9),host.dp(11));caption.setTag("card-caption");caption.setAlpha(0f);card.addView(caption,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));}
        final List<View> content=new ArrayList<>(List.of(posterView,fade,topRow,label));if(caption!=null)content.add(caption);
        if(!anime.type().isBlank())host.store.type(anime.url(),anime.type());if(!subtitle.isBlank())host.store.publication(anime.url(),subtitle);
        TextView[] pair={state,type};
        final Runnable showFavorite=()->{boolean saved=host.store.isFavorite(anime.url());favoriteBadge.setVisibility(saved?View.VISIBLE:View.GONE);favoriteBadge.setContentDescription(saved?"En favoritos":"");};
        host.observeProgress(card,showFavorite);
        host.addProgress(card,()->host.store.lastEpisode(anime.url()));
        FrameLayout skeleton=new FrameLayout(host);skeleton.setTag("card-skeleton");skeleton.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        GradientDrawable skeletonBg=TvUi.background(host,0xFF1A2331,0);skeletonBg.setCornerRadius(host.dp(18));skeletonBg.setColors(new int[]{0xFF182130,0xFF243044,0xFF182130});skeletonBg.setOrientation(GradientDrawable.Orientation.TL_BR);skeleton.setBackground(skeletonBg);
        LinearLayout bars=host.column();bars.setGravity(Gravity.BOTTOM);bars.setPadding(host.dp(12),0,host.dp(12),host.dp(14));
        View lineLong=new View(host);GradientDrawable longBg=TvUi.background(host,0x33FFFFFF,0);longBg.setCornerRadius(host.dp(4));lineLong.setBackground(longBg);bars.addView(lineLong,new LinearLayout.LayoutParams(-1,host.dp(9)));
        View lineShort=new View(host);GradientDrawable shortBg=TvUi.background(host,0x22FFFFFF,0);shortBg.setCornerRadius(host.dp(4));lineShort.setBackground(shortBg);LinearLayout.LayoutParams shortSize=new LinearLayout.LayoutParams(-1,host.dp(7));shortSize.topMargin=host.dp(6);shortSize.rightMargin=host.dp(34);bars.addView(lineShort,shortSize);
        skeleton.addView(bars,new FrameLayout.LayoutParams(-1,-1));card.addView(skeleton,new FrameLayout.LayoutParams(-1,-1));
        final Runnable[] revealNow=new Runnable[1];
        revealNow[0]=()->{
            if(revealed[0]||!metaReady[0]||!posterReady[0])return;revealed[0]=true;
            if(tags.getVisibility()!=View.VISIBLE)tags.setVisibility(View.VISIBLE);
            skeleton.setVisibility(View.GONE);
            for(View view:content)view.setAlpha(1f);
        };
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewDetachedFromWindow(View v){List<TextView[]> waiting=pendingTags.get(anime.url());if(waiting!=null){waiting.remove(pair);if(waiting.isEmpty())pendingTags.remove(anime.url());}metaReveal.remove(type);posterReveal.remove(card);}
            public void onViewAttachedToWindow(View v){
                String knownType=anime.type().isBlank()?host.store.type(anime.url()):anime.type(),knownStatus=host.store.status(anime.url());updateTag(type,knownType);updateTag(state,knownStatus);String storedPoster=host.store.poster(anime.url());boolean missingPoster=storedPoster.isBlank()&&(horizontalRecent||anime.image().isBlank());
                final Runnable posterLoaded=()->{posterReady[0]=true;revealNow[0].run();};posterReveal.put(card,posterLoaded);
                String currentPoster=!storedPoster.isBlank()?storedPoster:horizontalRecent?"":anime.image();
                if(currentPoster.isBlank())posterReady[0]=true;else host.image((ImageView)posterView,currentPoster,host.dp(180),posterLoaded,posterLoaded);
                final boolean[] done={!host.source.needsCardMetadata()||(!knownType.isBlank()&&!knownStatus.isBlank())};boolean needsRequest=!done[0]||missingPoster;metaReady[0]=!needsRequest;
                final Runnable markMeta=()->{done[0]=true;metaReady[0]=true;revealNow[0].run();};
                if(needsRequest){
                    List<TextView[]> waiting=pendingTags.computeIfAbsent(anime.url(),key->new ArrayList<>());if(!waiting.contains(pair))waiting.add(pair);metaReveal.put(type,markMeta);
                    if(typeRequests.add(anime.url()))host.metadata.execute(()->{try{Detail resolved=Sources.forUrl(anime.url(),host.source,host.adultMode).metadata(anime);host.store.type(anime.url(),resolved.anime().type());host.store.status(anime.url(),resolved.status());host.store.poster(anime.url(),resolved.anime().image());host.main.post(()->{typeRequests.remove(anime.url());List<TextView[]> targets=pendingTags.remove(anime.url());if(!host.isDestroyed()&&targets!=null)for(TextView[] target:targets){updateTag(target[1],host.store.type(anime.url()));updateTag(target[0],host.store.status(anime.url()));FrameLayout targetCard=cardOf(target[0]);if(targetCard!=null){String resolvedPoster=host.store.poster(anime.url());Runnable cardPoster=posterReveal.get(targetCard);if(!resolvedPoster.isBlank())host.image((ImageView)targetCard.getChildAt(0),resolvedPoster,host.dp(180),cardPoster,cardPoster);else if(cardPoster!=null)cardPoster.run();}Runnable ready=metaReveal.remove(target[1]);if(ready!=null)ready.run();}});}catch(Exception ignored){host.main.post(()->{typeRequests.remove(anime.url());List<TextView[]> failed=pendingTags.remove(anime.url());if(failed!=null)for(TextView[] target:failed){Runnable ready=metaReveal.remove(target[1]);if(ready!=null)ready.run();}});}});
                }
                showFavorite.run();revealNow[0].run();
                host.main.postDelayed(()->{if(!card.isAttachedToWindow())return;showFavorite.run();if(!revealed[0]){metaReady[0]=true;posterReady[0]=true;revealNow[0].run();}},1800);
            }
        });
        card.setOnClickListener(v->{if(host.detailView==null)host.returnFocus=card;action.run();});return card;
    }
    static FrameLayout cardOf(View view){for(View v=view;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)if(v instanceof FrameLayout)return (FrameLayout)v;return null;}
    TextView cardTag(String value,int color){TextView tag=host.text(value,10);tag.setSingleLine(true);tag.setEllipsize(android.text.TextUtils.TruncateAt.END);tag.setGravity(Gravity.CENTER);tag.setPadding(host.dp(6),host.dp(3),host.dp(6),host.dp(3));tag.setMinimumHeight(host.dp(20));GradientDrawable chip=TvUi.background(host,color,0);chip.setCornerRadius(host.dp(7));tag.setBackground(chip);updateTag(tag,value);return tag;}
    void updateTag(TextView tag,String value){if("status".equals(tag.getTag()))tag.setBackground(TvUi.background(host,value.equalsIgnoreCase("En emisión")?0xE6236B50:(value.equalsIgnoreCase("Próximamente")||value.equalsIgnoreCase("Estreno"))?0xE66E5928:value.equalsIgnoreCase("Finalizado")?0xE69F303C:0xE638414E,0));tag.setText(value);tag.setVisibility(value.isBlank()?View.GONE:View.VISIBLE);}
    View landscape(String title,String subtitle,String url,Runnable action) {
        FrameLayout card=new TvUi.EpisodeCard(host);TvUi.focus(card);card.setPadding(host.dp(5),host.dp(5),host.dp(5),host.dp(5));card.setBackground(TvUi.background(host,0x00000000,0));View posterView=host.poster(url);posterView.setTag("card-poster");card.addView(posterView,new FrameLayout.LayoutParams(-1,-1));
        View fade=new View(host);fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00080B11,0x99080B11,0xF5080B11}));card.addView(fade,new FrameLayout.LayoutParams(-1,host.dp(104),Gravity.BOTTOM));
        TextView label=host.text(title,16);label.setTypeface(null,android.graphics.Typeface.BOLD);label.setMaxLines(1);label.setEllipsize(android.text.TextUtils.TruncateAt.END);label.setPadding(host.dp(12),host.dp(6),host.dp(12),host.dp(10));card.addView(label,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        TvUi.Icon play=new TvUi.Icon(host,"play");play.tint(TvUi.ACCENT);play.setPadding(host.dp(15),host.dp(15),host.dp(15),host.dp(15));android.graphics.drawable.GradientDrawable playCircle=TvUi.background(host,0x99101219,0);playCircle.setShape(android.graphics.drawable.GradientDrawable.OVAL);playCircle.setStroke(host.dp(2),0xCCFFFFFF);play.setBackground(playCircle);play.setVisibility(View.GONE);FrameLayout.LayoutParams playSize=new FrameLayout.LayoutParams(host.dp(58),host.dp(58),Gravity.CENTER);playSize.bottomMargin=host.dp(12);card.addView(play,playSize);
        GradientDrawable idleCard=TvUi.background(host,0xE0141B26,0x22FFFFFF);idleCard.setCornerRadius(host.dp(18));card.setBackground(idleCard);
        card.setOnFocusChangeListener((v,focused)->{TvUi.refreshFocus(v);play.setVisibility(focused?View.VISIBLE:View.GONE);if(focused)host.prefetchNeighbors(v,host.dp(180));});card.setContentDescription(title+(subtitle.isBlank()?"":", "+subtitle));card.setOnClickListener(v->action.run());return card;
    }
    void addNewBadge(FrameLayout card){
        TextView badge=host.text("NUEVO",10);badge.setTag("new-episode-badge");badge.setTypeface(null,android.graphics.Typeface.BOLD);badge.setLetterSpacing(.08f);badge.setTextColor(0xFF061018);GradientDrawable bg=new GradientDrawable();bg.setColor(0xFF66CCFF);bg.setCornerRadius(host.dp(8));badge.setBackground(bg);badge.setPadding(host.dp(8),host.dp(3),host.dp(8),host.dp(3));FrameLayout.LayoutParams size=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);size.setMargins(host.dp(10),host.dp(40),0,0);card.addView(badge,size);
    }
}
