package com.tnbank.mobile.ui.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentUtilitiesBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import java.util.ArrayList;
import java.util.List;

public final class UtilitiesFragment extends Fragment {
    private static final String[] CATEGORIES={"BILL","MOBILE_TOPUP","FLIGHT","MOVIE","HOTEL","ECOMMERCE"};
    private FragmentUtilitiesBinding binding;private UtilitiesViewModel viewModel;
    private List<BankAccount>accounts=new ArrayList<>();private List<UtilityItem>catalog=new ArrayList<>(),visibleItems=new ArrayList<>();
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i,@Nullable ViewGroup c,@Nullable Bundle s){binding=FragmentUtilitiesBinding.inflate(i,c,false);return binding.getRoot();}
    @Override public void onViewCreated(@NonNull View v,@Nullable Bundle s){if(!RootNavigator.requireRole(this, UserRole.CUSTOMER))return;viewModel=new ViewModelProvider(this).get(UtilitiesViewModel.class);
        binding.categorySpinner.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,CATEGORIES));
        String requested=getArguments()==null?"":getArguments().getString("category","");for(int index=0;index<CATEGORIES.length;index++)if(CATEGORIES[index].equals(requested))binding.categorySpinner.setSelection(index);
        binding.categorySpinner.setOnItemSelectedListener(new SimpleSelection(){@Override public void selected(int p){refreshItems();}});
        binding.lookupButton.setOnClickListener(x->lookup());binding.prepareUtilityButton.setOnClickListener(x->prepare());binding.commitUtilityButton.setOnClickListener(x->viewModel.commit(text(binding.utilityOtpInput)));
        viewModel.getState().observe(getViewLifecycleOwner(),this::render);viewModel.load();}
    private void lookup(){UtilityItem item=selectedItem();if(item!=null)viewModel.lookup(item.getId(),text(binding.targetInput));}
    private void prepare(){if(accounts.isEmpty()||selectedItem()==null)return;UtilityItem item=selectedItem();long amount=item.getPriceMinor();
        UtilitiesViewModel.State state=viewModel.getState().getValue();if("BILL".equals(category())){if(state.quote==null){showError(getString(R.string.lookup_bill_first));return;}amount=state.quote.getAmountMinor();}
        viewModel.prepare(accounts.get(binding.utilitySourceSpinner.getSelectedItemPosition()).getId(),item,text(binding.targetInput),amount);}
    private void render(UtilitiesViewModel.State s){binding.utilityProgress.setVisibility(s.loading?View.VISIBLE:View.GONE);showError(s.error);
        if(accounts.size()!=s.accounts.size()){accounts=s.accounts;List<String>names=new ArrayList<>();for(BankAccount a:accounts)names.add(mask(a.getAccountNumber())+" • "+a.getBalanceMinor()+" VND");binding.utilitySourceSpinner.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,names));}
        if(catalog.size()!=s.catalog.size()){catalog=s.catalog;refreshItems();}binding.lookupButton.setVisibility("BILL".equals(category())?View.VISIBLE:View.GONE);
        if(s.quote!=null)binding.utilityQuote.setText(getString(R.string.utility_quote,s.quote.getItemName(),s.quote.getTargetReference(),s.quote.getAmountMinor()));
        if(s.otp!=null){binding.utilityOtpGroup.setVisibility(View.VISIBLE);binding.utilityDemoOtp.setText(getString(R.string.otp_demo_code,s.otp.getDemoCode(),s.otp.getExpiresAt()));}
        if(s.order!=null&&"COMPLETED".equals(s.order.getStatus())){binding.utilityReceipt.setVisibility(View.VISIBLE);binding.utilityReceipt.setText(receipt(s.order));binding.utilityReceipt.announceForAccessibility(binding.utilityReceipt.getText());}
        List<String>history=new ArrayList<>();for(UtilityOrder o:s.history)history.add(receipt(o));binding.utilityHistory.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_list_item_1,history));binding.utilityHistoryEmpty.setVisibility(history.isEmpty()?View.VISIBLE:View.GONE);}
    private void refreshItems(){if(binding==null)return;visibleItems=new ArrayList<>();for(UtilityItem i:catalog)if(category().equals(i.getCategory()))visibleItems.add(i);
        binding.utilityItemSpinner.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,visibleItems));binding.lookupButton.setVisibility("BILL".equals(category())?View.VISIBLE:View.GONE);}
    private UtilityItem selectedItem(){int p=binding.utilityItemSpinner.getSelectedItemPosition();return p>=0&&p<visibleItems.size()?visibleItems.get(p):null;}
    private String category(){int p=binding.categorySpinner.getSelectedItemPosition();return CATEGORIES[Math.max(0,p)];}
    private String receipt(UtilityOrder o){return getString(R.string.utility_receipt,o.getCategory(),o.getItemName(),o.getTargetReference(),o.getAmountMinor(),o.getStatus(),o.getTransactionId(),o.getCompletedAt());}
    private void showError(String message){boolean visible=message!=null&&!message.isEmpty();if(visible)FeedbackRenderer.error(binding.utilityError,message);else FeedbackRenderer.hide(binding.utilityError);}
    private static String mask(String v){return v.length()<=4?v:"••••"+v.substring(v.length()-4);}private static String text(android.widget.TextView v){return v.getText().toString().trim();}
    @Override public void onDestroyView(){binding=null;super.onDestroyView();}
    private abstract static class SimpleSelection implements android.widget.AdapterView.OnItemSelectedListener{public abstract void selected(int p);@Override public void onItemSelected(android.widget.AdapterView<?>a,View v,int p,long id){selected(p);}@Override public void onNothingSelected(android.widget.AdapterView<?>a){}}
}
