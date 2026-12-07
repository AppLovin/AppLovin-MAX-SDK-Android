package com.applovin.mediation.adapters;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.applovin.mediation.MaxReward;
import com.applovin.mediation.adapter.MaxAdapterError;
import com.applovin.mediation.adapter.MaxInterstitialAdapter;
import com.applovin.mediation.adapter.MaxRewardedAdapter;
import com.applovin.mediation.adapter.MaxSignalProvider;
import com.applovin.mediation.adapter.listeners.MaxInterstitialAdapterListener;
import com.applovin.mediation.adapter.listeners.MaxRewardedAdapterListener;
import com.applovin.mediation.adapter.listeners.MaxSignalCollectionListener;
import com.applovin.mediation.adapter.parameters.MaxAdapterInitializationParameters;
import com.applovin.mediation.adapter.parameters.MaxAdapterParameters;
import com.applovin.mediation.adapter.parameters.MaxAdapterResponseParameters;
import com.applovin.mediation.adapter.parameters.MaxAdapterSignalCollectionParameters;
import com.applovin.mediation.adapters.adjoeads.BuildConfig;
import com.applovin.sdk.AppLovinSdk;

import java.util.concurrent.atomic.AtomicBoolean;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import io.adjoe.wave.dsp.ads.AdjoeAds;
import io.adjoe.wave.dsp.ads.AdjoeAdsAdDisplayFailureException;
import io.adjoe.wave.dsp.ads.AdjoeAdsAdLoadFailureException;
import io.adjoe.wave.dsp.ads.AdjoeAdsException;
import io.adjoe.wave.dsp.ads.AdjoeAdsInitializationListener;
import io.adjoe.wave.dsp.ads.AdjoeAdsInterstitialAd;
import io.adjoe.wave.dsp.ads.AdjoeAdsInterstitialAdListener;
import io.adjoe.wave.dsp.ads.AdjoeAdsInterstitialAdLoadListener;
import io.adjoe.wave.dsp.ads.AdjoeAdsReward;
import io.adjoe.wave.dsp.ads.AdjoeAdsRewardedAd;
import io.adjoe.wave.dsp.ads.AdjoeAdsRewardedAdListener;
import io.adjoe.wave.dsp.ads.AdjoeAdsRewardedAdLoadListener;
import io.adjoe.wave.dsp.ads.BiddingTokenListener;

public class AdjoeAdsMediationAdapter
        extends MediationAdapterBase
        implements MaxSignalProvider, MaxInterstitialAdapter, MaxRewardedAdapter
{
    private static final AtomicBoolean        initialized = new AtomicBoolean();
    private static       InitializationStatus status;

    private AdjoeAdsInterstitialAd interstitialAd;
    private AdjoeAdsRewardedAd     rewardedAd;

    private InterstitialAdListener interstitialAdListener;
    private RewardedAdListener     rewardedAdListener;

    public AdjoeAdsMediationAdapter(AppLovinSdk sdk) { super( sdk ); }

    @Override
    public void initialize(final MaxAdapterInitializationParameters parameters, @Nullable final Activity activity, final OnCompletionListener onCompletionListener)
    {
        if ( initialized.compareAndSet( false, true ) )
        {
            status = InitializationStatus.INITIALIZING;

            Application application = (Application) getApplicationContext();
            final Bundle serverParameters = parameters.getServerParameters();
            final String sdkHash = serverParameters.getString( "sdk_hash" );
            log( "Initializing adjoe Ads SDK with SDK hash: " + sdkHash + "..." );

            AdjoeAds.initialize( application, sdkHash, new AdjoeAdsInitializationListener()
            {
                @Override
                public void onInitializationCompleted()
                {
                    log( "adjoe Ads SDK initialized" );
                    status = InitializationStatus.INITIALIZED_UNKNOWN;
                    onCompletionListener.onCompletion( status, null );
                }
            } );
        }
        else
        {
            log( "adjoe Ads SDK attempted initialization already" );
            onCompletionListener.onCompletion( status, null );
        }
    }

    @Override
    public String getSdkVersion()
    {
        return AdjoeAds.getVersion();
    }

    @Override
    public String getAdapterVersion()
    {
        return BuildConfig.VERSION_NAME;
    }

    @Override
    public void onDestroy()
    {
        log( "Destroy called for adapter " + this );

        interstitialAdListener = null;
        rewardedAdListener = null;
    }

    //region MaxSignalProvider Methods

    @Override
    public void collectSignal(final MaxAdapterSignalCollectionParameters parameters, @Nullable final Activity activity, final MaxSignalCollectionListener callback)
    {
        log( "Collecting signal..." );

        updateUserConsent( parameters );

        AdjoeAds.getBidToken( new BiddingTokenListener()
        {
            @Override
            public void onTokenReady(@NonNull final String bidToken)
            {
                callback.onSignalCollected( bidToken );
            }
        } );
    }

    //endregion

    //region MaxInterstitialAdAdapter Methods

    @Override
    public void loadInterstitialAd(final MaxAdapterResponseParameters parameters, @Nullable final Activity activity, final MaxInterstitialAdapterListener listener)
    {
        final String placementId = parameters.getThirdPartyAdPlacementId();
        final String bidResponse = parameters.getBidResponse();
        log( "Loading interstitial ad for placement id: " + placementId + "..." );

        updateUserConsent( parameters );

        interstitialAdListener = new InterstitialAdListener( placementId, listener );
        AdjoeAds.loadInterstitialAdFromToken( bidResponse, placementId, interstitialAdListener );
    }

    @Override
    public void showInterstitialAd(final MaxAdapterResponseParameters parameters, @Nullable final Activity activity, final MaxInterstitialAdapterListener listener)
    {
        final String placementId = parameters.getThirdPartyAdPlacementId();
        log( "Showing interstitial ad for placement id: " + placementId + "..." );

        if ( interstitialAd.isAvailable() )
        {
            interstitialAd.setListener( interstitialAdListener );
            interstitialAd.show();
        }
        else
        {
            log("Unable to show interstitial ad for placement id: " + placementId + " - ad unavailable.");
            listener.onInterstitialAdDisplayFailed( new MaxAdapterError( MaxAdapterError.AD_DISPLAY_FAILED,
                    MaxAdapterError.AD_NOT_READY.getCode(),
                    MaxAdapterError.AD_NOT_READY.getMessage() ) );
        }
    }

    //endregion

    //region MaxRewardedAdAdapter Methods

    @Override
    public void loadRewardedAd(final MaxAdapterResponseParameters parameters, @Nullable final Activity activity, final MaxRewardedAdapterListener listener)
    {
        final String placementId = parameters.getThirdPartyAdPlacementId();
        final String bidResponse = parameters.getBidResponse();
        log( "Loading rewarded ad for placement id: " + placementId + "..." );

        updateUserConsent( parameters );

        rewardedAdListener = new RewardedAdListener( placementId, listener );
        AdjoeAds.loadRewardedAdFromToken( bidResponse, placementId, rewardedAdListener );
    }

    @Override
    public void showRewardedAd(final MaxAdapterResponseParameters parameters, @Nullable final Activity activity, final MaxRewardedAdapterListener listener)
    {
        final String placementId = parameters.getThirdPartyAdPlacementId();
        log( "Showing rewarded ad for placement id: " + placementId + "..." );

        configureReward( parameters );

        if ( rewardedAd.isAvailable() )
        {
            rewardedAd.setListener( rewardedAdListener );
            rewardedAd.show();
        }
        else
        {
            log("Unable to show rewarded ad for placement id: " + placementId + " - ad unavailable.");
            listener.onRewardedAdDisplayFailed( new MaxAdapterError( MaxAdapterError.AD_DISPLAY_FAILED,
                    MaxAdapterError.AD_NOT_READY.getCode(),
                    MaxAdapterError.AD_NOT_READY.getMessage() ) );
        }
    }

    //endregion

    //region Helper Methods

    private void updateUserConsent(final MaxAdapterParameters parameters)
    {
        Boolean hasUserConsent = parameters.hasUserConsent();
        if ( hasUserConsent != null )
        {
            AdjoeAds.setHasUserConsent( hasUserConsent );
        }

        Boolean isDoNotSell = parameters.isDoNotSell();
        if ( isDoNotSell != null )
        {
            AdjoeAds.setDoNotSell( isDoNotSell );
        }
    }

    private static MaxAdapterError toMaxError(final AdjoeAdsException adjoeAdsException)
    {
        MaxAdapterError adapterError = MaxAdapterError.UNSPECIFIED;

        if ( adjoeAdsException instanceof AdjoeAdsAdLoadFailureException.ConnectionError )
        {
            adapterError = MaxAdapterError.NO_CONNECTION;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdLoadFailureException.NotInitialized )
        {
            adapterError = MaxAdapterError.NOT_INITIALIZED;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdLoadFailureException.PlacementIdMismatch )
        {
            adapterError = MaxAdapterError.INVALID_CONFIGURATION;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdLoadFailureException.PlacementTypeMismatch )
        {
            adapterError = MaxAdapterError.INVALID_CONFIGURATION;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdLoadFailureException.RetrievalError )
        {
            adapterError = MaxAdapterError.INTERNAL_ERROR;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdDisplayFailureException.AdExpired )
        {
            adapterError = MaxAdapterError.AD_EXPIRED;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdDisplayFailureException.ConnectionError )
        {
            adapterError = MaxAdapterError.NO_CONNECTION;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdDisplayFailureException.NotAvailable )
        {
            adapterError = MaxAdapterError.AD_NOT_READY;
        }
        else if ( adjoeAdsException instanceof AdjoeAdsAdDisplayFailureException.ShowError )
        {
            adapterError = MaxAdapterError.AD_DISPLAY_FAILED;
        }

        return new MaxAdapterError( adapterError, adjoeAdsException.getCodeNumber(), adjoeAdsException.getMessage() );
    }

    //endregion

    //region Ad Listeners

    private class InterstitialAdListener
            implements AdjoeAdsInterstitialAdLoadListener, AdjoeAdsInterstitialAdListener
    {
        private final String                         placementId;
        private final MaxInterstitialAdapterListener listener;

        private InterstitialAdListener(final String placementId, final MaxInterstitialAdapterListener listener)
        {
            this.placementId = placementId;
            this.listener = listener;
        }

        @Override
        public void onAdLoaded(@NonNull AdjoeAdsInterstitialAd ad)
        {
            log( "Interstitial ad loaded for placement id: " + placementId );
            interstitialAd = ad;
            listener.onInterstitialAdLoaded();
        }

        @Override
        public void onAdLoadFailed(@NonNull AdjoeAdsAdLoadFailureException loadFailureException)
        {
            MaxAdapterError adapterError = toMaxError( loadFailureException );
            log( "Interstitial ad (" + placementId + ") failed to load with error: " + adapterError );
            listener.onInterstitialAdLoadFailed( adapterError );
        }

        @Override
        public void onAdDisplayed()
        {
            log( "Interstitial ad displayed for placement id: " + placementId );
            listener.onInterstitialAdDisplayed();
        }

        @Override
        public void onAdDisplayFailed(@NonNull AdjoeAdsAdDisplayFailureException displayFailureException)
        {
            MaxAdapterError adapterError = toMaxError( displayFailureException );
            log( "Interstitial ad (" + placementId + ") failed to display with error: " + adapterError );
            listener.onInterstitialAdDisplayFailed( adapterError );
        }

        @Override
        public void onAdClicked()
        {
            log( "Interstitial ad clicked for placement id: " + placementId );
            listener.onInterstitialAdClicked();
        }

        @Override
        public void onAdClosed()
        {
            log( "Interstitial ad closed for placement id: " + placementId );
            listener.onInterstitialAdHidden();
        }
    }

    private class RewardedAdListener
            implements AdjoeAdsRewardedAdLoadListener, AdjoeAdsRewardedAdListener
    {
        private final String                     placementId;
        private final MaxRewardedAdapterListener listener;
        private       boolean                    hasGrantedReward;

        private RewardedAdListener(final String placementId, final MaxRewardedAdapterListener listener)
        {
            this.placementId = placementId;
            this.listener = listener;
        }

        @Override
        public void onAdLoaded(@NonNull AdjoeAdsRewardedAd ad)
        {
            log( "Rewarded ad loaded for placement id: " + placementId );
            rewardedAd = ad;
            listener.onRewardedAdLoaded();
        }

        @Override
        public void onAdLoadFailed(@NonNull AdjoeAdsAdLoadFailureException loadFailureException)
        {
            final MaxAdapterError adapterError = toMaxError( loadFailureException );
            log( "Rewarded ad (" + placementId + ") failed to load with error: " + adapterError );
            listener.onRewardedAdLoadFailed( adapterError );
        }

        @Override
        public void onAdDisplayed()
        {
            log( "Rewarded ad displayed for placement id: " + placementId );
            listener.onRewardedAdDisplayed();
        }

        @Override
        public void onAdDisplayFailed(@NonNull AdjoeAdsAdDisplayFailureException displayFailureException)
        {
            final MaxAdapterError adapterError = toMaxError( displayFailureException );
            log( "Rewarded ad (" + placementId + ") failed to display with error: " + adapterError );
            listener.onRewardedAdDisplayFailed( adapterError );
        }

        @Override
        public void onAdClicked()
        {
            log( "Rewarded ad clicked for placement id: " + placementId );
            listener.onRewardedAdClicked();
        }

        @Override
        public void onUserRewarded(@NonNull AdjoeAdsReward adjoeAdsReward)
        {
            log( "User earned reward for placement id: " + placementId );
            hasGrantedReward = true;
        }

        @Override
        public void onAdClosed()
        {
            if ( hasGrantedReward || shouldAlwaysRewardUser() )
            {
                final MaxReward reward = getReward();
                log( "Rewarded user with reward: " + reward );
                listener.onUserRewarded( reward );
            }

            log( "Rewarded ad hidden for placement id: " + placementId );
            listener.onRewardedAdHidden();
        }
    }

    //endregion
}
